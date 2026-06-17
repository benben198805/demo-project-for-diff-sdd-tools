package com.llmanalytics.api.dto;

import com.llmanalytics.domain.model.ProjectSourceType;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ProjectResponse(
        UUID id,
        String name,
        String description,
        OffsetDateTime createdAt,
        long experimentCount,
        long interactionCount,
        ProjectSourceType sourceType
) {}
