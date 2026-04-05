package com.springai.rag.controller;

import com.springai.rag.model.AnswerResponse;
import com.springai.rag.service.RagService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/ingest")
    public ResponseEntity<String> ingestDocument(
            @RequestParam("file") MultipartFile file) {
        try {
            String result = ragService.ingestDocument(file);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                    .body("Failed to ingest document: " + e.getMessage());
        }
    }

    @GetMapping("/ask")
    public ResponseEntity<AnswerResponse> askQuestion(
            @RequestParam String question) {
        try {
            AnswerResponse response = ragService.askQuestion(question);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}