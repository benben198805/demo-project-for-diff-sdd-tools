package com.llmanalytics.domain.import_;

import java.util.List;

public class CsvHeaderException extends RuntimeException {

    private final List<String> missingHeaders;

    public CsvHeaderException(String message, List<String> missingHeaders) {
        super(message);
        this.missingHeaders = List.copyOf(missingHeaders);
    }

    public List<String> getMissingHeaders() {
        return missingHeaders;
    }
}
