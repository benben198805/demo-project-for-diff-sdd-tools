package com.llmanalytics.api.dto;

public record ImportRowErrorResponse(
        int rowNumber,
        String field,
        String message
) {
}
