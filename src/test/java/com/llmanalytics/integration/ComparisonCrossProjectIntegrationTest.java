package com.llmanalytics.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.domain.model.ProjectSourceType;
import com.llmanalytics.domain.service.InteractionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ComparisonCrossProjectIntegrationTest {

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
    private InteractionService interactionService;

    private static final String API_KEY = "dev-key-change-in-production";

    @Test
    void compare_returnsMetricsForIterationsFromOwnAndExternalProjects() throws Exception {
        OffsetDateTime start = OffsetDateTime.now().minusSeconds(2);
        OffsetDateTime end = start.plusSeconds(2);

        CreateInteractionRequest ownReq = new CreateInteractionRequest(
                "My Agent", null,
                "Run A", null,
                "v1", null,
                "gpt-4o", "Own prompt", null,
                100, 50, start, end, null);

        CreateInteractionRequest externalReq = new CreateInteractionRequest(
                "Benchmark Agent", null,
                "External Run", null,
                "v1", null,
                "gpt-4o", "External prompt", null,
                200, 100, start, end, null);

        interactionService.ingest(ownReq, ProjectSourceType.OWN);
        interactionService.ingest(externalReq, ProjectSourceType.EXTERNAL);

        UUID ownProjectId = findProjectId("My Agent", "OWN");
        UUID externalProjectId = findProjectId("Benchmark Agent", "EXTERNAL");

        UUID ownExperimentId = findExperimentId(ownProjectId, "Run A");
        UUID externalExperimentId = findExperimentId(externalProjectId, "External Run");

        UUID ownIterationId = findIterationId(ownExperimentId, "v1");
        UUID externalIterationId = findIterationId(externalExperimentId, "v1");

        mockMvc.perform(get("/api/comparison")
                        .param("iterationIds", ownIterationId.toString())
                        .param("iterationIds", externalIterationId.toString())
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].iterationName").exists())
                .andExpect(jsonPath("$.data[1].iterationName").exists());
    }

    private UUID findProjectId(String name, String sourceType) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/projects?size=100")
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode content = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("content");

        for (JsonNode projectNode : content) {
            if (name.equals(projectNode.path("name").asText())
                    && sourceType.equals(projectNode.path("sourceType").asText())) {
                return UUID.fromString(projectNode.path("id").asText());
            }
        }
        throw new AssertionError("Project not found: " + name + " (" + sourceType + ")");
    }

    private UUID findExperimentId(UUID projectId, String name) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/projects/{projectId}/experiments", projectId)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode experiments = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data");

        for (JsonNode experimentNode : experiments) {
            if (name.equals(experimentNode.path("name").asText())) {
                return UUID.fromString(experimentNode.path("id").asText());
            }
        }
        throw new AssertionError("Experiment not found: " + name);
    }

    private UUID findIterationId(UUID experimentId, String name) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/experiments/{experimentId}/iterations", experimentId)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode iterations = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data");

        for (JsonNode iterationNode : iterations) {
            if (name.equals(iterationNode.path("name").asText())) {
                UUID id = UUID.fromString(iterationNode.path("id").asText());
                assertThat(id).isNotNull();
                return id;
            }
        }
        throw new AssertionError("Iteration not found: " + name);
    }
}
