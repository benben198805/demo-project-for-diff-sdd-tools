package com.llmanalytics.api.dto;

public record CsvImportError(
        Integer rowNumber,
        String field,
        String message,
        String rawValue
) {
    public CsvImportError(Integer rowNumber, String field, String message) {
        this(rowNumber, field, message, null);
    }
}
