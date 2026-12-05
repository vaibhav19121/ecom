package com.app.ecom.chat;

import com.app.ecom.chat.ChatDtos.Reply;
import com.app.ecom.chat.ChatDtos.SendRequest;
import com.app.ecom.common.exception.TooManyRequestsException;
import com.app.ecom.common.ratelimit.RateLimiter;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The chat limits must hold even when a client opens a fresh session for every message. */
class ChatRateLimitTest {

    private final ChatSessionRepository sessions = mock(ChatSessionRepository.class);
    private final ChatEngine engine = mock(ChatEngine.class);
    private final AssistantModel model = mock(AssistantModel.class);
    private final ChatService chat = new ChatService(sessions, engine, model, new RateLimiter(), 3, 2);

    @Test
    void sessionCreationIsLimitedPerClient() {
        chat.start(null, "ip:10.0.0.1");
        chat.start(null, "ip:10.0.0.1");
        assertThatThrownBy(() -> chat.start(null, "ip:10.0.0.1")).isInstanceOf(TooManyRequestsException.class);
        assertThatCode(() -> chat.start(null, "ip:10.0.0.2")).doesNotThrowAnyException();
    }

    @Test
    void messagesAreLimitedPerClientAcrossSessions() {
        when(sessions.findById(anyString())).thenAnswer(inv -> {
            ChatSession s = new ChatSession();
            s.setId(inv.getArgument(0));
            return Optional.of(s);
        });
        when(engine.respond(anyString(), any(), anyInt())).thenReturn(new ChatEngine.Result(new Reply("ok", null, null), true));
        SendRequest hi = new SendRequest("hi", null);

        for (int i = 0; i < 3; i++) {
            chat.begin("chat_" + i, hi, null, "ip:10.0.0.3");
        }
        assertThatThrownBy(() -> chat.begin("chat_new", hi, null, "ip:10.0.0.3")).isInstanceOf(TooManyRequestsException.class);
    }
}
