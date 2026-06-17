package com.llmanalytics.api.dto;

public record PeerProjectImportError(
        int row,
        String message
) {}
