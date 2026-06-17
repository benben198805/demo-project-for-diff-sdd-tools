package com.llmanalytics.api;

import com.llmanalytics.api.dto.IterationOptionResponse;
import com.llmanalytics.config.ApiKeyAuthFilter;
import com.llmanalytics.config.SecurityConfig;
import com.llmanalytics.domain.service.ComparisonService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = com.llmanalytics.api.controller.LlmPerfAnalyticsComparisonController.class)
@Import({SecurityConfig.class, ApiKeyAuthFilter.class})
class LlmPerfAnalyticsComparisonControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ComparisonService comparisonService;

    private static final String VALID_KEY = "dev-key-change-in-production";

    @Test
    void listIterationCatalog_returns200WithLabels() throws Exception {
        UUID iterId = UUID.randomUUID();
        List<IterationOptionResponse> options = List.of(
                new IterationOptionResponse(iterId, "My Project", "Exp", "Iter",
                        "My Project / Exp / Iter")
        );
        when(comparisonService.listIterationCatalog()).thenReturn(options);

        mockMvc.perform(get("/api/llm-perf-analytics/comparison/iteration-catalog")
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].label").value("My Project / Exp / Iter"));
    }
}
