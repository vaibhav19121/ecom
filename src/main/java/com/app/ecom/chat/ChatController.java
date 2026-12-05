package com.app.ecom.chat;

import com.app.ecom.chat.ChatDtos.SendRequest;
import com.app.ecom.chat.ChatDtos.SendResponse;
import com.app.ecom.chat.ChatDtos.Session;
import com.app.ecom.entity.User;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

/** The storefront assistant. Open to guests; a bearer token, if sent, unlocks the user's own orders and appointments. */
@Tag(name = "Chat", description = "Storefront assistant")
@RestController
@RequestMapping("/api/chat/sessions")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chatService;

    @PostMapping
    public ResponseEntity<Session> start(@AuthenticationPrincipal User user, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.start(user, clientKey(user, http)));
    }

    @PostMapping("/{sessionId}/messages")
    public SendResponse send(
        @PathVariable String sessionId,
        @Valid @RequestBody SendRequest request,
        @AuthenticationPrincipal User user,
        HttpServletRequest http
    ) {
        return chatService.send(sessionId, request, user, clientKey(user, http));
    }

    /**
     * Same as {@code /messages}, streamed as server-sent events: {@code start}, {@code delta}*, {@code message}.
     * Problems with the request (expired session, rate limit, empty text) are plain JSON errors, sent before the stream opens.
     */
    @PostMapping(value = "/{sessionId}/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<Flux<ServerSentEvent<Object>>> stream(
        @PathVariable String sessionId,
        @Valid @RequestBody SendRequest request,
        @AuthenticationPrincipal User user,
        HttpServletRequest http
    ) {
        ChatService.Turn turn = chatService.begin(sessionId, request, user, clientKey(user, http));
        return ResponseEntity.ok()
            .header(HttpHeaders.CACHE_CONTROL, "no-cache")
            .header("X-Accel-Buffering", "no") // stop nginx-style proxies from buffering the stream
            .body(chatService.stream(turn));
    }

    /**
     * Who the chat limits count against: the account when signed in, otherwise the client address
     * (behind Caddy this is the real address, via server.forward-headers-strategy).
     */
    private static String clientKey(User user, HttpServletRequest http) {
        return user != null ? "user:" + user.getId() : "ip:" + http.getRemoteAddr();
    }
}
