package com.llmanalytics.api.dto;

import java.util.List;

public record CsvImportResponse(
        int totalRows,
        int successCount,
        int failureCount,
        String message,
        List<CsvImportError> errors,
        List<CsvImportProjectSummary> projects
) {}
