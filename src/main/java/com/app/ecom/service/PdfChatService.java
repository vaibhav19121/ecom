package com.app.ecom.service;

import com.app.ecom.entity.ChatMessage;
import com.app.ecom.entity.Conversation;
import com.app.ecom.entity.MessageSource;
import com.app.ecom.enums.MessageRole;
import com.app.ecom.enums.MessageStatus;
import com.app.ecom.repository.ChatMessageRepository;
import com.app.ecom.repository.ConversationRepository;
import com.app.ecom.repository.MessageSourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;


@Service
@RequiredArgsConstructor
public class PdfChatService {

    private final ChatClient.Builder chatClientBuilder;
    private final VectorStore vectorStore;

    private final ConversationRepository conversationRepository;
    private final ChatMessageRepository messageRepository;
    private final MessageSourceRepository sourceRepository;

    public Flux<ServerSentEvent<Object>> askQuestion(
            UUID conversationId,
            Long userId,
            String documentId,
            String question) {

        // 1. Verify conversation ownership
        Conversation conversation = conversationRepository
                .findById(conversationId)
                .filter(c -> c.getUserId().equals(userId))
                .orElseThrow(() ->
                        new RuntimeException("Conversation not found"));

        // 2. Save user message
        ChatMessage userMessage = new ChatMessage();
        userMessage.setConversation(conversation);
        userMessage.setRole(MessageRole.USER);
        userMessage.setContent(question);
        userMessage.setStatus(MessageStatus.COMPLETED);

        messageRepository.save(userMessage);

        // 3. Create pending assistant message
        ChatMessage assistantMessage = new ChatMessage();
        assistantMessage.setConversation(conversation);
        assistantMessage.setRole(MessageRole.ASSISTANT);
        assistantMessage.setContent("");
        assistantMessage.setStatus(MessageStatus.PENDING);

        assistantMessage = messageRepository.save(assistantMessage);

        final ChatMessage savedAssistantMessage =
                messageRepository.save(assistantMessage);


        final UUID assistantMessageId = assistantMessage.getId();

        // 4. Retrieve relevant PDF chunks
        SearchRequest searchRequest = SearchRequest.builder()
                .query(question)
                .topK(5)
                .filterExpression(
                        "documentId == '" + documentId + "'"
                )
                .build();

        List<Document> documents =
                vectorStore.similaritySearch(searchRequest);

        if (documents.isEmpty()) {
            assistantMessage.setContent(
                    "I couldn't find relevant information in the PDF."
            );
            assistantMessage.setStatus(MessageStatus.COMPLETED);
            messageRepository.save(assistantMessage);

            return Flux.just(event("COMPLETE", Map.of(
                    "messageId", assistantMessageId,
                    "content", assistantMessage.getContent()
            )));
        }

        // 5. Prepare context
        String context = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n"));

        // 6. Create source references
        List<MessageSource> sources = documents.stream()
                .map(doc -> {
                    MessageSource source = new MessageSource();
                    source.setMessage(savedAssistantMessage);
                    source.setDocumentId(documentId);

                    Object page = doc.getMetadata().get("pageNumber");

                    if (page instanceof Number number) {
                        source.setPageNumber(number.intValue());
                    }

                    source.setChunkId(doc.getId());

                    return source;
                })
                .toList();

        // 7. Start LLM streaming
        StringBuilder fullResponse = new StringBuilder();

        ChatClient chatClient = chatClientBuilder.build();

        Flux<String> responseStream = chatClient.prompt()
                .system("""
                        You are a PDF assistant.
                        Answer using only the provided context.
                        If information is unavailable, say so.
                        Do not invent information.

                        Context:
                        """ + context)
                .user(question)
                .stream()
                .content();

        // 8. Return stream and persist final answer
        return Flux.concat(
                Flux.just(event("START", Map.of(
                        "messageId", assistantMessageId
                ))),

                responseStream
                        .publishOn(reactor.core.scheduler.Schedulers.boundedElastic())
                        .map(token -> {
                            fullResponse.append(token);

                            return event("CONTENT", Map.of(
                                    "messageId", assistantMessageId,
                                    "content", token
                            ));
                        })
                        .doOnComplete(() -> {
                            savedAssistantMessage.setContent(
                                    fullResponse.toString()
                            );

                            savedAssistantMessage.setStatus(
                                    MessageStatus.COMPLETED
                            );

                            messageRepository.save(savedAssistantMessage);
                            sourceRepository.saveAll(sources);
                        })
                        .doOnError(error -> {
                            savedAssistantMessage.setContent(
                                    fullResponse.toString()
                            );

                            savedAssistantMessage.setStatus(
                                    MessageStatus.FAILED
                            );

                            messageRepository.save(savedAssistantMessage);
                        })
                        .doOnCancel(() -> {
                            savedAssistantMessage.setContent(
                                    fullResponse.toString()
                            );

                            savedAssistantMessage.setStatus(
                                    MessageStatus.FAILED
                            );

                            messageRepository.save(savedAssistantMessage);
                        }),

                Flux.defer(() -> Flux.just(
                        event("SOURCES", sources.stream()
                                .map(source -> Map.of(
                                        "documentId", source.getDocumentId(),
                                        "pageNumber", source.getPageNumber() == null
                                                ? -1 : source.getPageNumber()
                                ))
                                .toList()),

                        event("COMPLETE", Map.of(
                                "messageId", assistantMessageId,
                                "status", "COMPLETED"
                        ))
                ))
        );
    }



    private ServerSentEvent<Object> event(
            String name,
            Object data) {

        return ServerSentEvent.builder(data)
                .event(name)
                .build();
    }
}
