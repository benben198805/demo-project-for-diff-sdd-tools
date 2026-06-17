package com.llmanalytics.domain.import_;

public class CsvSizeExceededException extends RuntimeException {

    public CsvSizeExceededException(long maxBytes) {
        super("CSV file exceeds maximum size of " + maxBytes + " bytes");
    }
}
