package com.llmanalytics.domain.import_;

import java.util.List;

public record ImportResult(
        int importedCount,
        int failedCount,
        List<ImportRowError> errors
) {
    public ImportResult {
        errors = List.copyOf(errors);
    }
}
