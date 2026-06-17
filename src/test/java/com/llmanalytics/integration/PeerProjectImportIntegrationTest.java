package com.llmanalytics.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class PeerProjectImportIntegrationTest {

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

    private static final String API_KEY = "dev-key-change-in-production";

    @Test
    void importCsv_thenCrossProjectComparison() throws Exception {
        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Home Project,Quality,Home Iter,gpt-4o,200,100,2026-06-01T09:00:00Z,2026-06-01T09:00:02Z
                Peer Project,Quality,Peer Iter,claude-3-5-sonnet-20241022,180,90,2026-06-01T10:00:00Z,2026-06-01T10:00:03Z
                """;

        mockMvc.perform(multipart("/api/peer-projects/import")
                        .file(new MockMultipartFile("file", "import.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rowsImported").value(2));

        UUID homeIterId = findIterationId("Home Project", "Quality", "Home Iter");
        UUID peerIterId = findIterationId("Peer Project", "Quality", "Peer Iter");

        mockMvc.perform(get("/api/cross-project-comparison")
                        .param("homeIterationIds", homeIterId.toString())
                        .param("peerIterationIds", peerIterId.toString())
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[?(@.role=='home')]").exists())
                .andExpect(jsonPath("$.data[?(@.role=='peer')]").exists());
    }

    private UUID findIterationId(String projectName, String experimentName, String iterationName) throws Exception {
        MvcResult projects = mockMvc.perform(get("/api/projects")
                        .param("size", "100")
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode projectsData = objectMapper.readTree(projects.getResponse().getContentAsString()).get("data").get("content");
        String projectId = null;
        for (JsonNode project : projectsData) {
            if (projectName.equals(project.get("name").asText())) {
                projectId = project.get("id").asText();
                break;
            }
        }
        assertThat(projectId).isNotNull();

        MvcResult experiments = mockMvc.perform(get("/api/projects/{id}/experiments", projectId)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode experimentsData = objectMapper.readTree(experiments.getResponse().getContentAsString()).get("data");
        String experimentId = null;
        for (JsonNode experiment : experimentsData) {
            if (experimentName.equals(experiment.get("name").asText())) {
                experimentId = experiment.get("id").asText();
                break;
            }
        }
        assertThat(experimentId).isNotNull();

        MvcResult iterations = mockMvc.perform(get("/api/experiments/{id}/iterations", experimentId)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode iterationsData = objectMapper.readTree(iterations.getResponse().getContentAsString()).get("data");
        for (JsonNode iteration : iterationsData) {
            if (iterationName.equals(iteration.get("name").asText())) {
                return UUID.fromString(iteration.get("id").asText());
            }
        }
        throw new AssertionError("Iteration not found: " + iterationName);
    }
}
