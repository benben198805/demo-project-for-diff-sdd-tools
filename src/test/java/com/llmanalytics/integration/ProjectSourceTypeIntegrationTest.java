package com.llmanalytics.integration;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.domain.model.Project;
import com.llmanalytics.domain.model.ProjectSourceType;
import com.llmanalytics.domain.repository.ProjectRepository;
import com.llmanalytics.domain.service.InteractionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Testcontainers
class ProjectSourceTypeIntegrationTest {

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
    private InteractionService interactionService;

    @Autowired
    private ProjectRepository projectRepository;

    @Test
    void ingest_sameProjectNameDifferentSourceTypes_createsTwoProjects() {
        OffsetDateTime start = OffsetDateTime.now().minusSeconds(2);
        OffsetDateTime end = start.plusSeconds(2);

        CreateInteractionRequest ownReq = new CreateInteractionRequest(
                "Benchmark Agent", "Own project",
                "Own Experiment", null,
                "v1", null,
                "gpt-4o", "Own prompt", null,
                100, 50, start, end, null);

        CreateInteractionRequest externalReq = new CreateInteractionRequest(
                "Benchmark Agent", "External benchmark",
                "External Experiment", null,
                "v1", null,
                "gpt-4o", "External prompt", null,
                100, 50, start, end, null);

        interactionService.ingest(ownReq, ProjectSourceType.OWN);
        interactionService.ingest(externalReq, ProjectSourceType.EXTERNAL);

        List<Project> benchmarkProjects = projectRepository.findAll().stream()
                .filter(project -> "benchmark agent".equals(project.getNormalisedName()))
                .toList();

        assertThat(benchmarkProjects).hasSize(2);
        assertThat(benchmarkProjects)
                .extracting(Project::getSourceType)
                .containsExactlyInAnyOrder(ProjectSourceType.OWN, ProjectSourceType.EXTERNAL);

        interactionService.ingest(ownReq, ProjectSourceType.OWN);

        List<Project> afterReingest = projectRepository.findAll().stream()
                .filter(project -> "benchmark agent".equals(project.getNormalisedName()))
                .toList();
        assertThat(afterReingest).hasSize(2);
    }
}
