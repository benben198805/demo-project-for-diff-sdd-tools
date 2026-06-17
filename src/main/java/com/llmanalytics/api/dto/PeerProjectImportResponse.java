package com.llmanalytics.api.dto;

import java.util.List;

public record PeerProjectImportResponse(
        int rowsTotal,
        int rowsImported,
        int rowsFailed,
        int homeProjectRowsImported,
        List<PeerProjectImportError> errors,
        List<String> projectsAffected,
        int interactionCount
) {}
