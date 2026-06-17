package com.llmanalytics.api.controller;

import com.llmanalytics.api.SuccessEnvelope;
import com.llmanalytics.api.dto.IterationOptionResponse;
import com.llmanalytics.domain.service.ComparisonService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/llm-perf-analytics/comparison")
@RequiredArgsConstructor
public class LlmPerfAnalyticsComparisonController {

    private final ComparisonService comparisonService;

    @GetMapping("/iteration-catalog")
    public ResponseEntity<SuccessEnvelope<List<IterationOptionResponse>>> listIterationCatalog() {
        return ResponseEntity.ok(SuccessEnvelope.of(comparisonService.listIterationCatalog()));
    }
}
