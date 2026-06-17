package com.llmanalytics.domain.service;

import com.llmanalytics.api.dto.CrossProjectIterationMetrics;
import com.llmanalytics.api.dto.IterationMetrics;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CrossProjectComparisonService {

    private final ComparisonService comparisonService;

    public List<CrossProjectIterationMetrics> compare(List<UUID> homeIterationIds, List<UUID> peerIterationIds) {
        List<UUID> homeIds = homeIterationIds == null ? List.of() : homeIterationIds;
        List<UUID> peerIds = peerIterationIds == null ? List.of() : peerIterationIds;

        if (homeIds.size() + peerIds.size() < 2) {
            throw new IllegalArgumentException("Cross-project comparison requires at least 2 iteration IDs");
        }

        Set<UUID> homeSet = new HashSet<>(homeIds);
        List<UUID> allIds = new ArrayList<>(homeIds.size() + peerIds.size());
        allIds.addAll(homeIds);
        allIds.addAll(peerIds);

        List<IterationMetrics> metrics = comparisonService.compare(allIds);

        return metrics.stream()
                .map(m -> CrossProjectIterationMetrics.from(
                        m,
                        homeSet.contains(m.iterationId()) ? "home" : "peer"
                ))
                .toList();
    }
}
