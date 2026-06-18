package com.llmanalytics.api.dto;

public record CsvImportProjectSummary(
        String projectName,
        boolean created,
        int rowsImported,
        int rowsFailed
) {}
