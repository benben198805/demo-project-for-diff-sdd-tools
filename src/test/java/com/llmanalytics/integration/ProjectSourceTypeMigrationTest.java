package com.llmanalytics.integration;

import com.llmanalytics.domain.model.Project;
import com.llmanalytics.domain.model.ProjectSourceType;
import com.llmanalytics.domain.repository.ProjectRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
class ProjectSourceTypeMigrationTest {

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
    private ProjectRepository projectRepository;

    @Test
    void v3MigrationBackfillsOwnAndEnforcesCompositeUniqueness() {
        assertThat(projectRepository.findAll())
                .allMatch(project -> project.getSourceType() == ProjectSourceType.OWN);

        Project ownProject = projectRepository.save(Project.builder()
                .name("Benchmark Agent")
                .normalisedName("benchmark agent")
                .sourceType(ProjectSourceType.OWN)
                .build());

        Project externalProject = projectRepository.save(Project.builder()
                .name("Benchmark Agent")
                .normalisedName("benchmark agent")
                .sourceType(ProjectSourceType.EXTERNAL)
                .build());

        assertThat(ownProject.getId()).isNotNull();
        assertThat(externalProject.getId()).isNotNull();
        assertThat(ownProject.getId()).isNotEqualTo(externalProject.getId());

        assertThatThrownBy(() -> projectRepository.saveAndFlush(Project.builder()
                        .name("Benchmark Agent Duplicate")
                        .normalisedName("benchmark agent")
                        .sourceType(ProjectSourceType.OWN)
                        .build()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
