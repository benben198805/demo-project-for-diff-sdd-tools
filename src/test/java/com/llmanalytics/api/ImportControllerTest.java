package com.llmanalytics.api;

import com.llmanalytics.domain.import_.ImportResult;
import com.llmanalytics.domain.import_.ImportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = com.llmanalytics.api.controller.ImportController.class)
@Import({GlobalExceptionHandler.class,
         com.llmanalytics.config.SecurityConfig.class,
         com.llmanalytics.config.ApiKeyAuthFilter.class})
class ImportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ImportService importService;

    private static final String VALID_KEY = "dev-key-change-in-production";

    @Test
    void uploadCsv_withApiKey_returns200() throws Exception {
        when(importService.importCsv(any())).thenReturn(new ImportResult(1, 0, List.of()));

        byte[] csvBytes = new ClassPathResource("csv/valid-single-row.csv").getInputStream().readAllBytes();
        MockMultipartFile file = new MockMultipartFile("file", "valid-single-row.csv", "text/csv", csvBytes);

        mockMvc.perform(multipart("/api/import/csv")
                        .file(file)
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedCount").value(1))
                .andExpect(jsonPath("$.data.failedCount").value(0));
    }

    @Test
    void uploadCsv_missingApiKey_returns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "test.csv", "text/csv", "a,b".getBytes());

        mockMvc.perform(multipart("/api/import/csv").file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void uploadCsv_emptyFile_returns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "empty.csv", "text/csv", new byte[0]);

        mockMvc.perform(multipart("/api/import/csv")
                        .file(file)
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isBadRequest());
    }

    @Test
    void downloadSample_withApiKey_returns200AndCsv() throws Exception {
        mockMvc.perform(get("/api/import/sample.csv")
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("source_type")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("own")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("external")));
    }

    @Test
    void downloadSample_missingApiKey_returns401() throws Exception {
        mockMvc.perform(get("/api/import/sample.csv"))
                .andExpect(status().isUnauthorized());
    }
}
