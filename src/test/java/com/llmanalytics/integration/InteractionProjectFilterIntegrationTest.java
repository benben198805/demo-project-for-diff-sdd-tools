package com.llmanalytics.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.CreateInteractionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class InteractionProjectFilterIntegrationTest {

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
    void listInteractions_filtersByProjectId() throws Exception {
        OffsetDateTime start = OffsetDateTime.now().minusSeconds(2);
        OffsetDateTime end = start.plusSeconds(2);

        String projectAId = ingest("Filter Project A", "Exp A", "v1", start, end);
        ingest("Filter Project B", "Exp B", "v1", start, end);

        MvcResult listResult = mockMvc.perform(get("/api/interactions")
                        .header("X-API-Key", API_KEY)
                        .param("projectId", projectAId)
                        .param("size", "50"))
                .andExpect(status().isOk())
                .andReturn();

        var page = objectMapper.readTree(listResult.getResponse().getContentAsString()).get("data");
        assertThat(page.get("totalElements").asInt()).isEqualTo(1);
        assertThat(page.get("content").get(0).get("projectId").asText()).isEqualTo(projectAId);
        assertThat(page.get("content").get(0).get("projectName").asText()).isEqualTo("Filter Project A");
    }

    private String ingest(String projectName, String experimentName, String iterationName,
                          OffsetDateTime start, OffsetDateTime end) throws Exception {
        CreateInteractionRequest req = new CreateInteractionRequest(
                projectName, null, experimentName, null, iterationName, null,
                "gpt-4o", "prompt", null, 100, 50, start, end, null);

        MvcResult postResult = mockMvc.perform(post("/api/interactions")
                        .header("X-API-Key", API_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(postResult.getResponse().getContentAsString())
                .get("data").get("projectId").asText();
    }
}
