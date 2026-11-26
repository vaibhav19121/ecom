package com.app.ecom.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
@Slf4j
public class AiService {

    private final ChatClient chatClient;

    public AiService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public String generateResponse(String question) {
        String res = chatClient.prompt()
                .user(question)
                .call()
                .content();
        log.info(res);
        return res;
    }

    public Flux<String> streamResponse(String question) {

        return chatClient.prompt()
                .user(question)
                .stream()
                .content();
    }
}
