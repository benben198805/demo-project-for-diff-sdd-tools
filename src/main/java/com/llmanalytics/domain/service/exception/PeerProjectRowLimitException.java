package com.llmanalytics.domain.service.exception;

public class PeerProjectRowLimitException extends RuntimeException {

    public static final int MAX_ROWS = 1000;

    public PeerProjectRowLimitException() {
        super("Import exceeds the v1 limit of " + MAX_ROWS + " data rows");
    }
}
