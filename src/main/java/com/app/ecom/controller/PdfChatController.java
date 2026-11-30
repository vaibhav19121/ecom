package com.app.ecom.controller;

import com.app.ecom.common.response.ApiResponse;
import com.app.ecom.dto.ChatRequest;
import com.app.ecom.dto.CreateConversationRequest;
import com.app.ecom.dto.PageResponse;
import com.app.ecom.entity.ChatMessage;
import com.app.ecom.entity.Conversation;
import com.app.ecom.entity.User;
import com.app.ecom.service.ChatHistoryService;
import com.app.ecom.service.ConversationService;
import com.app.ecom.service.PdfChatService;
import com.app.ecom.service.PdfIngestionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.apache.tomcat.util.net.openssl.ciphers.Authentication;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.util.UUID;


@Tag(name = "PDF Chat", description = "Upload PDFs and chat with them")
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class PdfChatController {

    private final PdfChatService pdfChatService;
    private final ConversationService conversationService;
    private final PdfIngestionService pdfIngestionService;
    private final ChatHistoryService chatHistoryService;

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
        @AuthenticationPrincipal User user) {


        return pdfChatService.askQuestion(
                conversationId,
                user.getId(),
                request.getDocumentId(),
                request.getQuestion()
        );
    }

    @GetMapping("/conversation")
    public ResponseEntity<PageResponse<Conversation>> getConversations(@AuthenticationPrincipal User user,
                                                                       @RequestParam(defaultValue = "0") int page,
                                                                       @RequestParam(defaultValue = "10") int size){
        Page<Conversation> res = conversationService.getAllConversation(user.getId(),page,size);
        return ResponseEntity.ok(PageResponse.from(res));
    }

    @PostMapping("/conversation")
    public ResponseEntity<ApiResponse<Conversation>> createConversation(@AuthenticationPrincipal User user,@RequestBody CreateConversationRequest req){
        Conversation res = conversationService.createConversation(req,user.getId());
        return ResponseEntity.ok(ApiResponse.success("New Conversation created.",res));
    }

    @GetMapping("/chat")
    public ResponseEntity<PageResponse<ChatMessage>> getChatById(@RequestParam UUID conversationId,
                                                                 @AuthenticationPrincipal User user,
                                                                 @RequestParam(defaultValue = "0") int page,
                                                                 @RequestParam(defaultValue = "10") int size){
        Page<ChatMessage> res =  chatHistoryService.getMessages(conversationId,user.getId(),page,size);
        return ResponseEntity.ok(PageResponse.from(res));
    }

}
