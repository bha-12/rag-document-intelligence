package com.springai.rag.model;

import lombok.Data;

@Data
public class QuestionRequest {
    private String question;
    private String documentPath;
}