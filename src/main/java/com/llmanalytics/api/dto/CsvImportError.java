package com.llmanalytics.api.dto;

public record CsvImportError(
        int rowNumber,
        String field,
        String message
) {}
