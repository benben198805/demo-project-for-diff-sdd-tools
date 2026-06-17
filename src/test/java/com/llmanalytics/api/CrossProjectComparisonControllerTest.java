package com.llmanalytics.api;

import com.llmanalytics.api.dto.CrossProjectIterationMetrics;
import com.llmanalytics.config.ApiKeyAuthFilter;
import com.llmanalytics.config.SecurityConfig;
import com.llmanalytics.domain.service.CrossProjectComparisonService;
import com.llmanalytics.domain.service.exception.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = com.llmanalytics.api.controller.CrossProjectComparisonController.class)
@Import({SecurityConfig.class, ApiKeyAuthFilter.class})
class CrossProjectComparisonControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CrossProjectComparisonService crossProjectComparisonService;

    private static final String VALID_KEY = "dev-key-change-in-production";

    @Test
    void compare_homeAndPeer_returns200() throws Exception {
        UUID homeId = UUID.randomUUID();
        UUID peerId = UUID.randomUUID();
        when(crossProjectComparisonService.compare(anyList(), anyList())).thenReturn(List.of(
                metric(homeId, "home"),
                metric(peerId, "peer")
        ));

        mockMvc.perform(get("/api/cross-project-comparison")
                        .param("homeIterationIds", homeId.toString())
                        .param("peerIterationIds", peerId.toString())
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].role").value("home"));
    }

    @Test
    void compare_oneId_returns400() throws Exception {
        UUID homeId = UUID.randomUUID();
        when(crossProjectComparisonService.compare(anyList(), anyList()))
                .thenThrow(new IllegalArgumentException("Cross-project comparison requires at least 2 iteration IDs"));

        mockMvc.perform(get("/api/cross-project-comparison")
                        .param("homeIterationIds", homeId.toString())
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void compare_unknownId_returns404() throws Exception {
        when(crossProjectComparisonService.compare(anyList(), anyList()))
                .thenThrow(new EntityNotFoundException("Iteration not found"));

        mockMvc.perform(get("/api/cross-project-comparison")
                        .param("homeIterationIds", UUID.randomUUID().toString())
                        .param("peerIterationIds", UUID.randomUUID().toString())
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isNotFound());
    }

    private CrossProjectIterationMetrics metric(UUID id, String role) {
        return new CrossProjectIterationMetrics(
                id, "Iter", 200.0, 100.0, 50.0, 150.0, 1.0, BigDecimal.valueOf(0.01), 5L, role);
    }
}
