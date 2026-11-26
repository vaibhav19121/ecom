package com.app.ecom.service;

import com.app.ecom.common.response.ApiResponse;
import com.app.ecom.dto.CreateConversationRequest;
import com.app.ecom.entity.Conversation;
import com.app.ecom.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;

    public ResponseEntity<ApiResponse<Conversation>> createConversation(CreateConversationRequest req, Long userId){
        Conversation conversation = new Conversation();
        conversation.setUserId(userId);
        conversation.setTitle(req.title());
        Conversation res = conversationRepository.save(conversation);
        return ResponseEntity.ok(ApiResponse.success("New Conversation created.",res));
    }

    public ResponseEntity<ApiResponse<List<Conversation>>> getAllConversation(Long user_id){
        List<Conversation> res = conversationRepository.findByUserId(user_id);
        return ResponseEntity.ok(ApiResponse.success("Conversation fetched successfully.",res));
    }
}
