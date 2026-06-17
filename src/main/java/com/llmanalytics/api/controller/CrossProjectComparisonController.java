package com.llmanalytics.api.controller;

import com.llmanalytics.api.SuccessEnvelope;
import com.llmanalytics.api.dto.CrossProjectIterationMetrics;
import com.llmanalytics.domain.service.CrossProjectComparisonService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/cross-project-comparison")
@RequiredArgsConstructor
public class CrossProjectComparisonController {

    private final CrossProjectComparisonService crossProjectComparisonService;

    @GetMapping
    public ResponseEntity<SuccessEnvelope<List<CrossProjectIterationMetrics>>> compare(
            @RequestParam(required = false) List<UUID> homeIterationIds,
            @RequestParam(required = false) List<UUID> peerIterationIds) {
        return ResponseEntity.ok(SuccessEnvelope.of(
                crossProjectComparisonService.compare(homeIterationIds, peerIterationIds)));
    }
}
