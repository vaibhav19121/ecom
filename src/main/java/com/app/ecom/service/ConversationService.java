package com.app.ecom.service;

import com.app.ecom.dto.CreateConversationRequest;
import com.app.ecom.entity.Conversation;
import com.app.ecom.repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;


@Service
@RequiredArgsConstructor
public class ConversationService {

    private final ConversationRepository conversationRepository;

    public Conversation createConversation(CreateConversationRequest req, Long userId){
        Conversation conversation = new Conversation();
        conversation.setUserId(userId);
        conversation.setTitle(req.title());
        return conversationRepository.save(conversation);
    }

    public Page<Conversation> getAllConversation(Long user_id, int page, int size){
        Pageable pageable = PageRequest.of(page,size, Sort.by(Sort.Direction.DESC, "updatedAt"));
        return conversationRepository.findByUserIdOrderByUpdatedAtDesc(user_id,pageable);
    }
}
