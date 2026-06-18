package com.llmanalytics.api;

import com.llmanalytics.api.controller.ProjectImportController;
import com.llmanalytics.api.dto.*;
import com.llmanalytics.config.ApiKeyAuthFilter;
import com.llmanalytics.config.SecurityConfig;
import com.llmanalytics.domain.service.ProjectImportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ProjectImportController.class)
@Import({GlobalExceptionHandler.class, SecurityConfig.class, ApiKeyAuthFilter.class})
class ProjectImportControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectImportService projectImportService;

    private static final String VALID_KEY = "dev-key-change-in-production";

    @Test
    void downloadCsvTemplate_withoutApiKey_returns200WithCsvContent() throws Exception {
        mockMvc.perform(get("/api/projects/import/csv-template"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"project-performance-import-template.csv\""))
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(content().string(containsString("project_name")))
                .andExpect(content().string(containsString("my-external-project")))
                .andExpect(content().string(containsString("Document Summarizer")));
    }

    @Test
    void importCsv_validFile_returns200WithSummary() throws Exception {
        CsvImportResponse response = new CsvImportResponse(
                2, 2, 0, null,
                List.of(),
                List.of(new CsvImportProjectSummary("my-project", true, 2, 0)));
        when(projectImportService.importCsv(any())).thenReturn(response);

        MockMultipartFile file = new MockMultipartFile(
                "file", "import.csv", "text/csv",
                "project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at\n".getBytes());

        mockMvc.perform(multipart("/api/projects/import/csv")
                        .file(file)
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRows").value(2))
                .andExpect(jsonPath("$.data.successCount").value(2))
                .andExpect(jsonPath("$.data.projects[0].projectName").value("my-project"))
                .andExpect(jsonPath("$.data.projects[0].created").value(true));
    }

    @Test
    void importCsv_missingApiKey_returns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "import.csv", "text/csv", "project_name\n".getBytes());

        mockMvc.perform(multipart("/api/projects/import/csv").file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void importCsv_invalidFile_returns400() throws Exception {
        when(projectImportService.importCsv(any()))
                .thenThrow(new IllegalArgumentException("File must be a CSV (.csv)"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "import.txt", MediaType.TEXT_PLAIN_VALUE, "not csv".getBytes());

        mockMvc.perform(multipart("/api/projects/import/csv")
                        .file(file)
                        .header("X-API-Key", VALID_KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }
}
