package com.app.ecom.chat;

import com.app.ecom.chat.ChatDtos.*;
import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.ratelimit.RateLimiter;
import com.app.ecom.entity.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Storefront chat. Rules and server-side tools answer first ({@link ChatEngine}); when they
 * don't understand and the LLM fallback is on, {@link AssistantModel} answers general store
 * questions. Replies are plain text, sent whole (JSON) or streamed (server-sent events).
 */
@Slf4j
@Service
public class ChatService {

    private static final int RATE_LIMIT = 15;
    private static final Duration RATE_WINDOW = Duration.ofMinutes(1);
    private static final Duration SESSION_WINDOW = Duration.ofHours(1);
    private static final String TOO_FAST = "You’re sending messages too quickly. Please wait a moment.";
    private static final Duration SESSION_IDLE = Duration.ofHours(12);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration MODEL_TIMEOUT = Duration.ofSeconds(25);
    private static final int MAX_MODEL_CHARS = 1000;

    private final ChatSessionRepository sessionRepository;
    private final ChatEngine engine;
    private final AssistantModel model;
    private final RateLimiter rateLimiter;
    private final int messagesPerClient;
    private final int sessionsPerClient;

    public ChatService(ChatSessionRepository sessionRepository, ChatEngine engine, AssistantModel model, RateLimiter rateLimiter,
                       @Value("${app.rate-limit.chat-messages-per-client:30}") int messagesPerClient,
                       @Value("${app.rate-limit.chat-sessions-per-client:20}") int sessionsPerClient) {
        this.sessionRepository = sessionRepository;
        this.engine = engine;
        this.model = model;
        this.rateLimiter = rateLimiter;
        this.messagesPerClient = messagesPerClient;
        this.sessionsPerClient = sessionsPerClient;
    }

    /**
     * One customer turn after validation. {@code reply} is final unless {@code needsModel}: then the
     * model answers, and {@code reply} is the rule-based fallback if it can't.
     */
    public record Turn(String sessionId, String question, Reply reply, boolean needsModel, int misses) {
    }

    @Transactional
    public Session start(User user, String clientKey) {
        // Sessions are free to create, so the message limits below also count per client, not just per session.
        rateLimiter.check("chat-session", clientKey, sessionsPerClient, SESSION_WINDOW,
            "Too many new conversations. Please continue an existing one or try again later.");
        ChatSession session = new ChatSession();
        session.setId("chat_" + hex(9));
        session.setUserId(user == null ? null : user.getId());
        Instant now = Instant.now();
        session.setCreatedAt(now);
        session.setLastActivityAt(now);
        sessionRepository.save(session);
        return new Session(session.getId(), List.of(message("msg_" + hex(6), Instant.now(), ChatEngine.greeting(user))));
    }

    /** Validates the message, applies the rate limit and runs the rules. Errors here are thrown before any reply starts. */
    @Transactional
    public Turn begin(String sessionId, SendRequest request, User user, String clientKey) {
        ChatSession session = sessionRepository.findById(sessionId)
            .orElseThrow(() -> new ConflictException("This chat has expired. Start a new conversation.", "session_expired",
                Map.of("session", "expired")));
        // A session is bound to the identity that started it; personal data never crosses accounts.
        if (!Objects.equals(session.getUserId(), user == null ? null : user.getId())) {
            throw new ConflictException("Your sign-in changed. Please start a new conversation.", "session_expired",
                Map.of("session", "expired"));
        }
        rateLimiter.check("chat", sessionId, RATE_LIMIT, RATE_WINDOW, TOO_FAST);
        rateLimiter.check("chat-client", clientKey, messagesPerClient, RATE_WINDOW, TOO_FAST);
        session.setLastActivityAt(Instant.now());

        String text = request.text() == null ? "" : request.text().trim();
        boolean escalate = "escalate".equals(request.action());
        if (!escalate && text.isEmpty()) {
            throw new IllegalArgumentException("Message is empty.");
        }

        if (escalate || ChatEngine.isEscalationRequest(text)) {
            session.setMisses(0);
            return new Turn(sessionId, text, escalation(user, session), false, 0);
        }

        ChatEngine.Result result = engine.respond(text, user, session.getMisses());
        boolean needsModel = !result.understood() && model.isEnabled();
        if (!needsModel) {
            session.setMisses(result.understood() ? 0 : session.getMisses() + 1);
        }
        return new Turn(sessionId, text, result.reply(), needsModel, session.getMisses());
    }

    /** The whole reply at once (JSON endpoint). */
    @Transactional
    public SendResponse send(String sessionId, SendRequest request, User user, String clientKey) {
        Turn turn = begin(sessionId, request, user, clientKey);
        Reply reply = turn.reply();
        if (turn.needsModel()) {
            String answer = null;
            try {
                answer = clean(String.join("", model.stream(turn.question()).collectList().block(MODEL_TIMEOUT)));
            } catch (RuntimeException ex) {
                log.warn("Chat model call failed; using the rule-based fallback", ex);
            }
            reply = answer == null || answer.isBlank() ? reply : modelReply(answer);
            recordOutcome(turn, answer != null && !answer.isBlank());
        }
        return new SendResponse(List.of(message("msg_" + hex(6), Instant.now(), reply)));
    }

    /**
     * The reply as server-sent events: {@code start} (id, createdAt), zero or more {@code delta}
     * (text to append), then {@code message} (the final message, which replaces the streamed text).
     * Rule-based replies are ready at once and come as a single {@code message}; model answers
     * stream as they are generated, and fall back to the rule-based reply if the model fails.
     */
    public Flux<ServerSentEvent<Object>> stream(Turn turn) {
        String id = "msg_" + hex(6);
        Instant createdAt = Instant.now();
        ServerSentEvent<Object> start = event("start", Map.of("id", id, "createdAt", createdAt));
        if (!turn.needsModel()) {
            return Flux.just(start, event("message", message(id, createdAt, turn.reply())));
        }

        StringBuilder answer = new StringBuilder();
        AtomicBoolean failed = new AtomicBoolean();
        Flux<ServerSentEvent<Object>> deltas = model.stream(turn.question())
            .timeout(MODEL_TIMEOUT)
            .takeWhile(chunk -> answer.length() < MAX_MODEL_CHARS)
            .doOnNext(answer::append)
            .map(chunk -> event("delta", Map.of("text", chunk)))
            .onErrorResume(ex -> {
                log.warn("Chat model stream failed; using the rule-based fallback", ex);
                failed.set(true);
                return Flux.empty();
            });
        Mono<ServerSentEvent<Object>> done = Mono.fromCallable(() -> {
            String clean = failed.get() ? "" : clean(answer.toString());
            boolean answered = !clean.isBlank();
            recordOutcome(turn, answered);
            return event("message", message(id, createdAt, answered ? modelReply(clean) : turn.reply()));
        });
        return Flux.concat(Flux.just(start), deltas, done);
    }

    private void recordOutcome(Turn turn, boolean answered) {
        sessionRepository.findById(turn.sessionId()).ifPresent(session -> {
            session.setMisses(answered ? 0 : turn.misses() + 1);
            sessionRepository.save(session);
        });
    }

    private static Reply modelReply(String answer) {
        return new Reply(answer, null, List.of("Talk to a person"));
    }

    /** Plain text only, capped. The client renders text, never HTML; this is defence in depth. */
    private static String clean(String answer) {
        if (answer == null) {
            return "";
        }
        String clean = answer.replaceAll("<[^>]*>", "").trim();
        return clean.length() > MAX_MODEL_CHARS ? clean.substring(0, MAX_MODEL_CHARS) + "…" : clean;
    }

    private static ServerSentEvent<Object> event(String name, Object data) {
        return ServerSentEvent.builder(data).event(name).build();
    }

    /**
     * Hands the conversation to people. There is no helpdesk integration yet: the ticket is
     * logged (without message content) for the support team to pick up.
     */
    private Reply escalation(User user, ChatSession session) {
        String ticketId = "SUP-" + (10_000 + RANDOM.nextInt(90_000));
        log.info("Chat escalation {} from session {} (user id {})", ticketId, session.getId(), session.getUserId());
        String text = user != null
            ? "I’ve passed this conversation to our support team. Someone will contact you on your registered number within 2 working hours (9 am–7 pm, Mon–Sat)."
            : "I’ve passed this conversation to our support team. For a call back, please sign in — or reach us directly at +91 80 4110 2200 (9 am–7 pm, Mon–Sat).";
        return new Reply(text, List.of(new EscalationBlock(ticketId, user != null ? "Call back" : "Phone")), null);
    }

    @Scheduled(fixedRate = 3_600_000)
    @Transactional
    public void purgeIdle() {
        Instant cutoff = Instant.now().minus(SESSION_IDLE);
        sessionRepository.deleteIdleSince(cutoff);
    }

    private static Message message(String id, Instant createdAt, Reply reply) {
        return new Message(id, "assistant", reply.text(), createdAt,
            reply.blocks() == null || reply.blocks().isEmpty() ? null : reply.blocks(), reply.suggestions());
    }

    private static String hex(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }
}
