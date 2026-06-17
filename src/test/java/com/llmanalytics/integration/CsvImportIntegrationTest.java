package com.llmanalytics.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class CsvImportIntegrationTest {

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
    void uploadSampleCsv_importsRowsAndCreatesHierarchy() throws Exception {
        byte[] csvBytes = new ClassPathResource("samples/interaction-import-sample.csv")
                .getInputStream()
                .readAllBytes();
        MockMultipartFile file = new MockMultipartFile("file", "interaction-import-sample.csv",
                "text/csv", csvBytes);

        MvcResult uploadResult = mockMvc.perform(multipart("/api/llm-perf-analytics/interaction-csv/upload")
                        .file(file)
                        .param("defaultProjectName", "Fallback Project")
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.importedRows").value(5))
                .andReturn();

        JsonNode data = objectMapper.readTree(uploadResult.getResponse().getContentAsString())
                .get("data");
        assertThat(data.get("projectCounts").get("My Project").asInt()).isEqualTo(3);
        assertThat(data.get("projectCounts").get("Reference Benchmark").asInt()).isEqualTo(2);

        mockMvc.perform(get("/api/interactions")
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(5));
    }

    @Test
    void uploadMultiProjectCsv_listsBothProjectsInCounts() throws Exception {
        byte[] csvBytes = new ClassPathResource("samples/interaction-import-sample.csv")
                .getInputStream()
                .readAllBytes();
        MockMultipartFile file = new MockMultipartFile("file", "multi-project.csv", "text/csv", csvBytes);

        mockMvc.perform(multipart("/api/llm-perf-analytics/interaction-csv/upload")
                        .file(file)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectCounts['My Project']").value(3))
                .andExpect(jsonPath("$.data.projectCounts['Reference Benchmark']").value(2));
    }
}
