package com.springai.rag.model;

import lombok.Data;

@Data
public class AnswerResponse {
    private String question;
    private String answer;
    private String sourceDocument;
    private long processingTimeMs;
}