package com.llmanalytics.api;

import com.llmanalytics.api.controller.ProjectImportController;
import com.llmanalytics.config.ApiKeyAuthFilter;
import com.llmanalytics.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ProjectImportController.class)
@Import({SecurityConfig.class, ApiKeyAuthFilter.class})
class ProjectImportControllerTest {

    @Autowired
    private MockMvc mockMvc;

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
}
