package com.app.ecom.service;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PdfIngestionService {

    private final VectorStore vectorStore;

    public  String ingestPdf(MultipartFile file){

        validatePdf(file);

        try {
            String documentId = UUID.randomUUID().toString();

            ByteArrayResource resource =
                    new ByteArrayResource(file.getBytes()) {
                        @Override
                        public String getFilename() {
                            return file.getOriginalFilename();
                        }
                    };

            PagePdfDocumentReader reader =
                    new PagePdfDocumentReader(resource);

            List<Document> documents = reader.get();

            if (documents.isEmpty()) {
                throw new IllegalArgumentException(
                        "No readable content found in PDF"
                );
            }

            TokenTextSplitter splitter =
                    TokenTextSplitter.builder()
                            .withChunkSize(800)
                            .build();

            List<Document> chunks = splitter.apply(documents);

            if (chunks.isEmpty()) {
                throw new IllegalArgumentException(
                        "Unable to generate PDF text chunks"
                );
            }

            for (Document chunk : chunks) {

                chunk.getMetadata().putAll(
                        Map.of(
                                "documentId", documentId,
                                "fileName", file.getOriginalFilename()
                        )
                );
            }

            vectorStore.add(chunks);

            return documentId;

        } catch (IOException e) {

            throw new RuntimeException(
                    "Failed to read uploaded PDF", e
            );
        }
    }

    private void validatePdf(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "PDF file cannot be empty"
            );
        }

        String filename = file.getOriginalFilename();

        if (filename == null ||
                !filename.toLowerCase().endsWith(".pdf")) {

            throw new IllegalArgumentException(
                    "Only PDF files are allowed"
            );
        }

        try {
            byte[] bytes = file.getBytes();

            // Check PDF magic signature
            if (bytes.length < 5 ||
                    bytes[0] != '%' ||
                    bytes[1] != 'P' ||
                    bytes[2] != 'D' ||
                    bytes[3] != 'F' ||
                    bytes[4] != '-') {

                throw new IllegalArgumentException(
                        "Invalid PDF file"
                );
            }

        } catch (IOException e) {
            throw new RuntimeException(
                    "Unable to validate PDF", e
            );
        }
    }


}
