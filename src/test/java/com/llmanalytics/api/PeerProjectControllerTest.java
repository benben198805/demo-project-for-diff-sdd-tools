package com.llmanalytics.api;

import com.llmanalytics.api.dto.PeerProjectImportResponse;
import com.llmanalytics.config.ApiKeyAuthFilter;
import com.llmanalytics.config.SecurityConfig;
import com.llmanalytics.domain.service.PeerProjectImportService;
import com.llmanalytics.domain.service.exception.PeerProjectCsvValidationException;
import com.llmanalytics.domain.service.exception.PeerProjectRowLimitException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = com.llmanalytics.api.controller.PeerProjectController.class)
@Import({SecurityConfig.class, ApiKeyAuthFilter.class})
class PeerProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PeerProjectImportService peerProjectImportService;

    private static final String VALID_KEY = "dev-key-change-in-production";

    @Test
    void import_validCsv_returns200() throws Exception {
        when(peerProjectImportService.importCsv(any(), isNull())).thenReturn(
                new PeerProjectImportResponse(3, 3, 0, 0, List.of(), List.of("Peer Bot"), 3));

        MockMultipartFile file = csvFile(validCsv());

        mockMvc.perform(multipart("/api/peer-projects/import")
                        .file(file)
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rowsImported").value(3));
    }

    @Test
    void import_missingColumns_returns422() throws Exception {
        when(peerProjectImportService.importCsv(any(), isNull()))
                .thenThrow(new PeerProjectCsvValidationException(List.of("model")));

        mockMvc.perform(multipart("/api/peer-projects/import")
                        .file(csvFile("project_name,experiment_name\nx,y"))
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void import_overRowLimit_returns413() throws Exception {
        when(peerProjectImportService.importCsv(any(), isNull()))
                .thenThrow(new PeerProjectRowLimitException());

        mockMvc.perform(multipart("/api/peer-projects/import")
                        .file(csvFile(validCsv()))
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isPayloadTooLarge());
    }

    @Test
    void import_withHomeProjectId_passesId() throws Exception {
        UUID homeId = UUID.randomUUID();
        when(peerProjectImportService.importCsv(any(), eq(homeId))).thenReturn(
                new PeerProjectImportResponse(2, 2, 0, 2, List.of(), List.of("My Bot"), 2));

        mockMvc.perform(multipart("/api/peer-projects/import")
                        .file(csvFile(validCsv()))
                        .param("homeProjectId", homeId.toString())
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.homeProjectRowsImported").value(2));
    }

    @Test
    void import_missingApiKey_returns401() throws Exception {
        mockMvc.perform(multipart("/api/peer-projects/import")
                        .file(csvFile(validCsv())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void downloadTemplate_returnsCsvAttachment() throws Exception {
        mockMvc.perform(get("/api/peer-projects/import-template")
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("peer-project-import-template.csv")))
                .andExpect(content().contentTypeCompatibleWith("text/csv"));
    }

    private MockMultipartFile csvFile(String content) {
        return new MockMultipartFile("file", "import.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }

    private String validCsv() {
        return """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Peer Bot,Exp,Iter,gpt-4o,100,50,2026-06-01T09:00:00Z,2026-06-01T09:00:02Z
                """;
    }
}
