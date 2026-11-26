package com.app.ecom.service;

import com.app.ecom.common.response.ApiResponse;
import com.app.ecom.dto.ChatMessageResponse;
import com.app.ecom.repository.ChatMessageRepository;
import com.app.ecom.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatHistoryService {

    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;

    public ResponseEntity<ApiResponse<List<ChatMessageResponse>>> getMessages(
            UUID conversationId,
            Long userId) {

        conversationRepository.findById(conversationId)
                .filter(c -> c.getUserId().equals(userId))
                .orElseThrow(() ->
                        new RuntimeException("Conversation not found"));

        return ResponseEntity.ok(ApiResponse.success("History fetched successfully",messageRepository
                .findByConversationIdOrderByCreatedAtAsc(conversationId)
                .stream()
                .map(message -> new ChatMessageResponse(
                        message.getId(),
                        message.getRole().name(),
                        message.getContent(),
                        message.getStatus().name(),
                        message.getCreatedAt()
                ))
                .toList()));
    }
}
