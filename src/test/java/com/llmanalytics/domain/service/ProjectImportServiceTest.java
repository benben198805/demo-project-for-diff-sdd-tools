package com.llmanalytics.domain.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.CsvImportResponse;
import com.llmanalytics.domain.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectImportServiceTest {

    @Mock
    private InteractionService interactionService;

    @Mock
    private ProjectRepository projectRepository;

    private ProjectImportService projectImportService;

    @BeforeEach
    void setUp() {
        projectImportService = new ProjectImportService(
                interactionService, projectRepository, new ObjectMapper());
    }

    @Test
    void importCsv_validRows_ingestsEachRow() {
        when(projectRepository.findByNormalisedName(any())).thenReturn(java.util.Optional.empty());

        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                proj-a,exp,iter,gpt-4o,100,50,2026-06-01T10:00:00Z,2026-06-01T10:00:01Z
                proj-b,exp,iter,gpt-4o,200,80,2026-06-01T11:00:00Z,2026-06-01T11:00:02Z
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file", "import.csv", "text/csv", csv.getBytes());

        CsvImportResponse response = projectImportService.importCsv(file);

        assertThat(response.totalRows()).isEqualTo(2);
        assertThat(response.successCount()).isEqualTo(2);
        assertThat(response.failureCount()).isEqualTo(0);
        assertThat(response.projects()).hasSize(2);
        verify(interactionService, times(2)).ingest(any());
    }

    @Test
    void importCsv_invalidRow_continuesImportingOthers() {
        when(projectRepository.findByNormalisedName(any())).thenReturn(java.util.Optional.empty());

        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                proj-a,exp,iter,gpt-4o,100,50,2026-06-01T10:00:00Z,2026-06-01T10:00:01Z
                proj-a,exp,iter,,100,50,2026-06-01T11:00:00Z,2026-06-01T11:00:02Z
                """;
        MockMultipartFile file = new MockMultipartFile(
                "file", "import.csv", "text/csv", csv.getBytes());

        CsvImportResponse response = projectImportService.importCsv(file);

        assertThat(response.successCount()).isEqualTo(1);
        assertThat(response.failureCount()).isEqualTo(1);
        assertThat(response.errors()).hasSize(1);
        assertThat(response.errors().get(0).field()).isEqualTo("model");
        verify(interactionService, times(1)).ingest(any());
    }

    @Test
    void importCsv_nonCsvExtension_throwsBadRequest() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "import.txt", "text/plain", "data".getBytes());

        assertThatThrownBy(() -> projectImportService.importCsv(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CSV");
    }
}
