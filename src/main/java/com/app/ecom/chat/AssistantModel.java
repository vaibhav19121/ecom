package com.app.ecom.chat;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * The optional LLM fallback for questions the rules don't understand. It only ever sees the
 * store policies and the customer's question: never personal data, orders or tokens.
 */
@Component
public class AssistantModel {

    private static final String SYSTEM = """
        You are the VoltDrive assistant for an Indian online store selling EV parts, chargers and accessories.
        Answer in at most 3 short sentences of plain text (no markdown, no HTML, no links).
        Only answer questions about the store, EV parts, charging and EV care, using the policies below.
        If you don't know, or the question needs account details, say so and suggest talking to a person.
        Never invent prices, stock levels, order details or policies.
        Store policies:
        """;

    private final ObjectProvider<ChatClient.Builder> chatClientBuilder;
    private final boolean enabled;

    public AssistantModel(ObjectProvider<ChatClient.Builder> chatClientBuilder,
                          @Value("${app.chat.llm-enabled:false}") boolean enabled) {
        this.chatClientBuilder = chatClientBuilder;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled && chatClientBuilder.getIfAvailable() != null;
    }

    /** The answer as it is generated, in text chunks. */
    public Flux<String> stream(String question) {
        ChatClient.Builder builder = chatClientBuilder.getIfAvailable();
        if (builder == null) {
            return Flux.empty();
        }
        return builder.build().prompt()
            .system(SYSTEM + ChatEngine.policyText())
            .user(question)
            .stream()
            .content();
    }
}
