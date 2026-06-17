package com.llmanalytics.api.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record CrossProjectIterationMetrics(
        UUID iterationId,
        String iterationName,
        Double avgLatencyMs,
        Double avgTokensIn,
        Double avgTokensOut,
        Double avgTotalTokens,
        Double toolCallRate,
        BigDecimal avgEstimatedCost,
        Long interactionCount,
        String role
) {
    public static CrossProjectIterationMetrics from(IterationMetrics metrics, String role) {
        return new CrossProjectIterationMetrics(
                metrics.iterationId(),
                metrics.iterationName(),
                metrics.avgLatencyMs(),
                metrics.avgTokensIn(),
                metrics.avgTokensOut(),
                metrics.avgTotalTokens(),
                metrics.toolCallRate(),
                metrics.avgEstimatedCost(),
                metrics.interactionCount(),
                role
        );
    }
}
