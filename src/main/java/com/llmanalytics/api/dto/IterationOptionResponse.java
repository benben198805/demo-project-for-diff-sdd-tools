package com.llmanalytics.api.dto;

import java.util.UUID;

public record IterationOptionResponse(
        UUID iterationId,
        String projectName,
        String experimentName,
        String iterationName,
        String label
) {}
