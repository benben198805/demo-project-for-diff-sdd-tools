package com.llmanalytics.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.domain.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ProjectImportIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("llmanalytics_test")
            .withUsername("test")
            .withPassword("test");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProjectRepository projectRepository;

    private static final String API_KEY = "dev-key-change-in-production";

    @Test
    void importCsv_createsNewProjectAndMergesExisting() throws Exception {
        seedExistingProject("Document Summarizer");

        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                brand-new-import,csv-exp,run-a,gpt-4o,100,50,2026-06-01T10:00:00Z,2026-06-01T10:00:01Z
                Document Summarizer,csv-exp,run-a,gpt-4o,200,80,2026-06-01T11:00:00Z,2026-06-01T11:00:02Z
                brand-new-import,csv-exp,run-a,,100,50,2026-06-01T12:00:00Z,2026-06-01T12:00:01Z
                """;

        MockMultipartFile file = new MockMultipartFile(
                "file", "import.csv", "text/csv", csv.getBytes());

        MvcResult result = mockMvc.perform(multipart("/api/projects/import/csv")
                        .file(file)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRows").value(3))
                .andExpect(jsonPath("$.data.successCount").value(2))
                .andExpect(jsonPath("$.data.failureCount").value(1))
                .andReturn();

        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
        assertThat(data.get("errors")).hasSize(1);
        assertThat(data.get("errors").get(0).get("field").asText()).isEqualTo("model");

        JsonNode projects = data.get("projects");
        assertThat(projects).hasSize(2);

        JsonNode newProject = findProjectSummary(projects, "brand-new-import");
        assertThat(newProject.get("created").asBoolean()).isTrue();
        assertThat(newProject.get("rowsImported").asInt()).isEqualTo(1);
        assertThat(newProject.get("rowsFailed").asInt()).isEqualTo(1);

        JsonNode existingProject = findProjectSummary(projects, "Document Summarizer");
        assertThat(existingProject.get("created").asBoolean()).isFalse();
        assertThat(existingProject.get("rowsImported").asInt()).isEqualTo(1);

        assertThat(projectRepository.findByNormalisedName(normaliseName("brand-new-import")))
                .isPresent();
    }

    @Test
    void importCsv_headerOnly_returnsEmptySummary() throws Exception {
        String csv = "project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at\n";
        MockMultipartFile file = new MockMultipartFile(
                "file", "import.csv", "text/csv", csv.getBytes());

        mockMvc.perform(multipart("/api/projects/import/csv")
                        .file(file)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalRows").value(0))
                .andExpect(jsonPath("$.data.successCount").value(0))
                .andExpect(jsonPath("$.data.failureCount").value(0))
                .andExpect(jsonPath("$.data.message").value("No data rows found in CSV"));
    }

    @Test
    void importCsv_missingRequiredColumns_returns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "import.csv", "text/csv", "experiment_name,model\nexp,gpt-4o\n".getBytes());

        mockMvc.perform(multipart("/api/projects/import/csv")
                        .file(file)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));
    }

    private void seedExistingProject(String name) {
        projectRepository.save(com.llmanalytics.domain.model.Project.builder()
                .name(name)
                .normalisedName(normaliseName(name))
                .description("seeded for import test")
                .build());
    }

    private JsonNode findProjectSummary(JsonNode projects, String projectName) {
        for (JsonNode project : projects) {
            if (projectName.equals(project.get("projectName").asText())) {
                return project;
            }
        }
        throw new AssertionError("Project summary not found: " + projectName);
    }

    private static String normaliseName(String name) {
        return name.trim().replaceAll("\\s+", " ").toLowerCase();
    }
}
