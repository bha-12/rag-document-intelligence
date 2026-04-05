package com.springai.rag.service;

import com.springai.rag.model.AnswerResponse;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.FileSystemResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class RagService {

    private final ChatClient chatClient;
    private final VectorStore vectorStore;

    public RagService(ChatClient.Builder builder, VectorStore vectorStore) {
        this.vectorStore = vectorStore;
        this.chatClient = builder
                .defaultSystem("""
                You are a precise document analysis assistant.
                When asked about work history or experience:
                - Always format as a structured table
                - Include: Period | Employer | Client | Role | Key Technologies
                - Be exhaustive — list ALL entries found
                - Never skip any entry
                
                For other questions:
                - Answer concisely and accurately
                - Only use information from the provided context
                - If not found say "Not found in document"
                """)
                .build();
    }

    public String ingestDocument(MultipartFile file) throws IOException {
        // Save uploaded file temporarily
        Path tempFile = Files.createTempFile("rag-", "-" + file.getOriginalFilename());
        Files.copy(file.getInputStream(), tempFile, StandardCopyOption.REPLACE_EXISTING);

        // Read PDF
        PagePdfDocumentReader pdfReader = new PagePdfDocumentReader(
                new FileSystemResource(tempFile.toFile())
        );
        List<Document> documents = pdfReader.get();

        // Split into chunks
        TokenTextSplitter splitter = new TokenTextSplitter();
        List<Document> chunks = splitter.apply(documents);

        // Add metadata to each chunk
        chunks.forEach(chunk -> {
            chunk.getMetadata().put("source", file.getOriginalFilename());
            chunk.getMetadata().put("type", "content");
        });

        // Generate summary chunk
        String fullText = documents.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n"));

        String summary = chatClient.prompt()
                .user(String.format("""
                You are a precise information extractor.
                Extract ONLY the following from this resume.
                Be exhaustive and list EVERYTHING you find.
                
                FORMAT YOUR RESPONSE EXACTLY LIKE THIS:
                
                COMPANIES: [list every company name]
                CLIENTS: [list every client name]
                ROLES: [list every job title]
                DATES: [list every date range]
                TECHNOLOGIES: [list every technology]
                CERTIFICATIONS: [list any certifications]
                
                RESUME TEXT:
                %s
                """, fullText))
                .call()
                .content();

        // Create summary document with special metadata
        Document summaryDoc = new Document(summary);
        summaryDoc.getMetadata().put("source", file.getOriginalFilename());
        summaryDoc.getMetadata().put("type", "summary");

        // Combine summary + content chunks
        List<Document> allDocs = new ArrayList<>();
        allDocs.add(summaryDoc);
        allDocs.addAll(chunks);

        // Store everything in pgvector
        vectorStore.add(allDocs);

        // Cleanup
        Files.deleteIfExists(tempFile);

        return String.format(
                "Document '%s' ingested successfully. " +
                        "1 summary chunk + %d content chunks = %d total stored in pgvector.",
                file.getOriginalFilename(), chunks.size(), allDocs.size()
        );
    }

    public AnswerResponse askQuestion(String question) {
        long startTime = System.currentTimeMillis();

        // Step 1 — Get ALL chunks
        List<Document> allDocs = vectorStore.similaritySearch(
                SearchRequest.builder()
                        .query(question)
                        .topK(12) // get all chunks
                        .build()
        );

        // Step 2 — Separate summary from content manually in Java
        List<Document> summaryDocs = allDocs.stream()
                .filter(doc -> "summary".equals(
                        doc.getMetadata().get("type")))
                .collect(Collectors.toList());

        List<Document> contentDocs = allDocs.stream()
                .filter(doc -> "content".equals(
                        doc.getMetadata().get("type")))
                .limit(5)
                .collect(Collectors.toList());

        // Step 3 — Always put summary first
        List<Document> combined = new ArrayList<>();
        combined.addAll(summaryDocs);
        combined.addAll(contentDocs);

        // Step 4 — Build context
        String context = combined.stream()
                .map(Document::getText)
                .collect(Collectors.joining("\n\n---\n\n"));

        // Step 5 — Ask Mistral
        String answer = chatClient
                .prompt()
                .user(String.format("""
                Context from document:
                %s
                
                Question: %s
                
                Important instructions:
                - Be comprehensive — include ALL information found
                - For work history questions format as table:
                  Period | Employer | Client | Role | Technologies
                - Never omit any entry from the document
                """, context, question))
                .call()
                .content();

        AnswerResponse response = new AnswerResponse();
        response.setQuestion(question);
        response.setAnswer(answer);
        response.setSourceDocument("Uploaded document");
        response.setProcessingTimeMs(System.currentTimeMillis() - startTime);

        return response;
    }
}