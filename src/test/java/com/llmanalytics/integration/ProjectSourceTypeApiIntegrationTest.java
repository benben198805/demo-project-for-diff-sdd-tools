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
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ProjectSourceTypeApiIntegrationTest {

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
    void getProjects_exposesSourceTypeForOwnAndExternalProjects() throws Exception {
        OffsetDateTime start = OffsetDateTime.now().minusSeconds(2);
        OffsetDateTime end = start.plusSeconds(2);

        CreateInteractionRequest ownReq = new CreateInteractionRequest(
                "Benchmark Agent", null,
                "Own Experiment", null,
                "v1", null,
                "gpt-4o", "Own prompt", null,
                100, 50, start, end, null);

        CreateInteractionRequest externalReq = new CreateInteractionRequest(
                "Benchmark Agent", null,
                "External Experiment", null,
                "v1", null,
                "gpt-4o", "External prompt", null,
                100, 50, start, end, null);

        interactionService.ingest(ownReq, ProjectSourceType.OWN);
        interactionService.ingest(externalReq, ProjectSourceType.EXTERNAL);

        MvcResult listResult = mockMvc.perform(get("/api/projects")
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray())
                .andReturn();

        JsonNode content = objectMapper.readTree(listResult.getResponse().getContentAsString())
                .path("data").path("content");

        List<String> sourceTypes = new ArrayList<>();
        String externalProjectId = null;
        for (JsonNode projectNode : content) {
            if ("Benchmark Agent".equals(projectNode.path("name").asText())) {
                sourceTypes.add(projectNode.path("sourceType").asText());
                if ("EXTERNAL".equals(projectNode.path("sourceType").asText())) {
                    externalProjectId = projectNode.path("id").asText();
                }
            }
        }

        assertThat(sourceTypes).containsExactlyInAnyOrder("OWN", "EXTERNAL");
        assertThat(externalProjectId).isNotBlank();

        mockMvc.perform(get("/api/projects/{id}", externalProjectId)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sourceType").value("EXTERNAL"));
    }
}
