package com.llmanalytics.integration;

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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class ImportIntegrationTest {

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
    void uploadValidCsv_importsRowAndReturnsCounts() throws Exception {
        byte[] csvBytes = new ClassPathResource("csv/valid-single-row.csv").getInputStream().readAllBytes();
        MockMultipartFile file = new MockMultipartFile("file", "valid-single-row.csv", "text/csv", csvBytes);

        MvcResult result = mockMvc.perform(multipart("/api/import/csv")
                        .file(file)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        var envelope = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(envelope.get("data").get("importedCount").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(envelope.get("data").get("failedCount").asInt()).isEqualTo(0);
    }

    @Test
    void uploadCsv_missingApiKey_returns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "test.csv", "text/csv", "a,b".getBytes());

        mockMvc.perform(multipart("/api/import/csv").file(file))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void downloadSample_returnsCsvWithOwnAndExternal() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/import/sample.csv")
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).contains("source_type", "own", "external");
    }

    @Test
    void uploadSampleCsv_parsesBothSourceTypes() throws Exception {
        byte[] csvBytes = new ClassPathResource("samples/interaction-import-sample.csv").getInputStream().readAllBytes();
        MockMultipartFile file = new MockMultipartFile("file", "interaction-import-sample.csv", "text/csv", csvBytes);

        MvcResult result = mockMvc.perform(multipart("/api/import/csv")
                        .file(file)
                        .header("X-API-Key", API_KEY))
                .andExpect(status().isOk())
                .andReturn();

        var envelope = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(envelope.get("data").get("importedCount").asInt()).isEqualTo(2);
        assertThat(envelope.get("data").get("failedCount").asInt()).isEqualTo(0);
    }
}
