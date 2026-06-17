package com.llmanalytics.domain.service.exception;

import java.util.List;

public class PeerProjectCsvValidationException extends RuntimeException {

    private final List<String> missingColumns;

    public PeerProjectCsvValidationException(String message) {
        super(message);
        this.missingColumns = List.of();
    }

    public PeerProjectCsvValidationException(List<String> missingColumns) {
        super("Missing required CSV columns: " + String.join(", ", missingColumns));
        this.missingColumns = missingColumns;
    }

    public List<String> missingColumns() {
        return missingColumns;
    }
}
