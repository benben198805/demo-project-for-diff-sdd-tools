package com.llmanalytics.domain.import_;

import java.util.List;

public record ImportRowError(
        int rowNumber,
        String field,
        String message
) {
}
