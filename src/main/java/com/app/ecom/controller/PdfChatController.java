package com.app.ecom.controller;

import com.app.ecom.common.response.ApiResponse;
import com.app.ecom.dto.ChatMessageResponse;
import com.app.ecom.dto.ChatRequest;
import com.app.ecom.dto.CreateConversationRequest;
import com.app.ecom.entity.Conversation;
import com.app.ecom.service.ChatHistoryService;
import com.app.ecom.service.ConversationService;
import com.app.ecom.service.PdfChatService;
import com.app.ecom.service.PdfIngestionService;
import lombok.RequiredArgsConstructor;
import org.apache.tomcat.util.net.openssl.ciphers.Authentication;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.UUID;


@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class PdfChatController {

    private final PdfChatService pdfChatService;
    private final ConversationService conversationService;
    private final PdfIngestionService pdfIngestionService;
    private final ChatHistoryService chatHistoryService;

    Long userId = 12L;

    @PostMapping(value = "/upload", consumes= MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<?>> uploadPdf(@RequestParam("file") MultipartFile file){

        String documentId = pdfIngestionService.ingestPdf(file);
        return ResponseEntity.ok(ApiResponse.success("document uploaded successfully",documentId));
    }


    @PostMapping(
            value = "/{conversationId}/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE
    )
    public Flux<ServerSentEvent<Object>> streamChat(
            @PathVariable UUID conversationId,
            @RequestBody ChatRequest request,
            Authentication authentication) {


        return pdfChatService.askQuestion(
                conversationId,
                userId,
                request.getDocumentId(),
                request.getQuestion()
        );
    }

    @GetMapping("/conversation")
    public ResponseEntity<ApiResponse<List<Conversation>>> getConversations(@RequestParam Long user_id){
        return conversationService.getAllConversation(user_id);
    }

    @PostMapping("/conversation")
    public ResponseEntity<ApiResponse<Conversation>> createConversation(@RequestBody CreateConversationRequest req){
        return  conversationService.createConversation(req,userId);
    }

    @GetMapping("/chat")
    public ResponseEntity<ApiResponse<List<ChatMessageResponse>>> getChatById(@RequestParam UUID conversationId){

        return chatHistoryService.getMessages(conversationId,userId);

    }

}
