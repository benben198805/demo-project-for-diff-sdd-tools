package com.llmanalytics.api.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CsvImportResponse(
        String fileName,
        Integer totalRows,
        Integer importedRows,
        Integer skippedRows,
        Map<String, Integer> projectCounts,
        List<CsvImportError> errors,
        List<UUID> importedInteractionIds
) {
    public CsvImportResponse(String fileName, Integer totalRows, Integer importedRows,
                             Integer skippedRows, Map<String, Integer> projectCounts,
                             List<CsvImportError> errors) {
        this(fileName, totalRows, importedRows, skippedRows, projectCounts, errors, List.of());
    }
}
