package com.llmanalytics.api;

import com.llmanalytics.api.dto.CsvImportError;
import com.llmanalytics.api.dto.CsvImportResponse;
import com.llmanalytics.config.ApiKeyAuthFilter;
import com.llmanalytics.config.SecurityConfig;
import com.llmanalytics.domain.service.CsvImportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = com.llmanalytics.api.controller.InteractionCsvController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, ApiKeyAuthFilter.class})
class InteractionCsvControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private CsvImportService csvImportService;

    private static final String VALID_KEY = "dev-key-change-in-production";

    @Test
    void upload_validCsv_returns200() throws Exception {
        CsvImportResponse response = new CsvImportResponse(
                "test.csv", 1, 1, 0, Map.of("My Project", 1), List.of());
        when(csvImportService.importCsv(any(), eq("My Project"))).thenReturn(response);

        MockMultipartFile file = new MockMultipartFile(
                "file", "test.csv", "text/csv",
                "experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at\n".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/llm-perf-analytics/interaction-csv/upload")
                        .file(file)
                        .param("defaultProjectName", "My Project")
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedRows").value(1));
    }

    @Test
    void upload_missingHeaders_returns400() throws Exception {
        when(csvImportService.importCsv(any(), any()))
                .thenThrow(new IllegalArgumentException("Missing required CSV headers: experiment_name"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "test.csv", "text/csv", "model,tokens_in\n".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/llm-perf-analytics/interaction-csv/upload")
                        .file(file)
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void upload_missingApiKey_returns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "test.csv", "text/csv", "x".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/llm-perf-analytics/interaction-csv/upload")
                        .file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void downloadSample_returnsCsvAttachment() throws Exception {
        byte[] sampleBytes = new ClassPathResource("samples/interaction-import-sample.csv")
                .getInputStream()
                .readAllBytes();

        mockMvc.perform(get("/api/llm-perf-analytics/interaction-csv/sample")
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        org.hamcrest.Matchers.containsString("llm-interaction-import-sample.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().bytes(sampleBytes));
    }
}
