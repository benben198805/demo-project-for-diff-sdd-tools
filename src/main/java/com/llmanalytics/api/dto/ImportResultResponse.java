package com.llmanalytics.api.dto;

import com.llmanalytics.domain.import_.ImportResult;
import com.llmanalytics.domain.import_.ImportRowError;

import java.util.List;

public record ImportResultResponse(
        int importedCount,
        int failedCount,
        List<ImportRowErrorResponse> errors
) {
    public static ImportResultResponse from(ImportResult result) {
        List<ImportRowErrorResponse> errorResponses = result.errors().stream()
                .map(ImportResultResponse::toErrorResponse)
                .toList();
        return new ImportResultResponse(result.importedCount(), result.failedCount(), errorResponses);
    }

    private static ImportRowErrorResponse toErrorResponse(ImportRowError error) {
        return new ImportRowErrorResponse(error.rowNumber(), error.field(), error.message());
    }
}
