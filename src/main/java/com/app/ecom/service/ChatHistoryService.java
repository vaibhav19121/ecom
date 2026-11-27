package com.app.ecom.service;

import com.app.ecom.entity.ChatMessage;
import com.app.ecom.repository.ChatMessageRepository;
import com.app.ecom.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatHistoryService {

    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;

    public Page<ChatMessage> getMessages(
            UUID conversationId,
            Long userId,
            int page,
            int size) {

        conversationRepository.findById(conversationId)
                .filter(c -> c.getUserId().equals(userId))
                .orElseThrow(() ->
                        new RuntimeException("Conversation not found"));

        Pageable pageable = PageRequest.of(page,size);

        return messageRepository
                .findByConversationIdOrderByCreatedAtDesc(conversationId,pageable);
    }

}
