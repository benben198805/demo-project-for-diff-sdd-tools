package com.llmanalytics.service;

import com.llmanalytics.api.dto.CsvImportError;
import com.llmanalytics.api.dto.CsvImportResponse;
import com.llmanalytics.api.dto.InteractionDetailResponse;
import com.llmanalytics.domain.service.CsvImportService;
import com.llmanalytics.domain.service.InteractionService;
import com.llmanalytics.domain.service.csv.CsvHeaderValidator;
import com.llmanalytics.domain.service.csv.CsvRowMapper;
import com.llmanalytics.domain.service.csv.CsvRowValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CsvImportServiceTest {

    @Mock
    private InteractionService interactionService;

    @Mock
    private PlatformTransactionManager transactionManager;

    private CsvImportService csvImportService;

    @BeforeEach
    void setUp() {
        lenient().when(transactionManager.getTransaction(any()))
                .thenReturn(new SimpleTransactionStatus());
        csvImportService = new CsvImportService(
                new CsvHeaderValidator(),
                new CsvRowValidator(),
                new CsvRowMapper(),
                interactionService,
                transactionManager
        );
    }

    @Test
    void importCsv_happyPath_importsAllRows() {
        String csv = """
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                Exp,Iter2,gpt-4o-mini,200,80,2026-06-17T10:01:00Z,2026-06-17T10:01:02Z
                """;
        MockMultipartFile file = csvFile("happy.csv", csv);

        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        when(interactionService.ingest(any())).thenReturn(
                detailResponse(id1, "My Project"),
                detailResponse(id2, "My Project")
        );

        CsvImportResponse response = csvImportService.importCsv(file, "My Project");

        assertThat(response.importedRows()).isEqualTo(2);
        assertThat(response.skippedRows()).isZero();
        assertThat(response.errors()).isEmpty();
        assertThat(response.projectCounts()).containsEntry("My Project", 2);
    }

    @Test
    void importCsv_partialRowFailure_reportsErrorsAndImportsValidRows() {
        String csv = """
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                Exp,Iter,gpt-4o,not-int,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                """;
        MockMultipartFile file = csvFile("partial.csv", csv);

        when(interactionService.ingest(any())).thenReturn(detailResponse(UUID.randomUUID(), "My Project"));

        CsvImportResponse response = csvImportService.importCsv(file, "My Project");

        assertThat(response.importedRows()).isEqualTo(1);
        assertThat(response.skippedRows()).isEqualTo(1);
        assertThat(response.errors()).hasSize(1);
        assertThat(response.errors().get(0).rowNumber()).isEqualTo(2);
    }

    @Test
    void importCsv_missingHeaders_rejectsEntireFile() {
        String csv = """
                model,tokens_in,tokens_out
                gpt-4o,100,50
                """;
        MockMultipartFile file = csvFile("bad-headers.csv", csv);

        assertThatThrownBy(() -> csvImportService.importCsv(file, "My Project"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Missing required CSV headers");
    }

    @Test
    void importCsv_allRowsFailed_listsEveryErrorWithRowNumber() {
        String csv = """
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Exp,Iter,gpt-4o,bad,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                Exp,Iter,gpt-4o,100,bad,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                """;
        MockMultipartFile file = csvFile("all-fail.csv", csv);

        CsvImportResponse response = csvImportService.importCsv(file, "My Project");

        assertThat(response.importedRows()).isZero();
        assertThat(response.skippedRows()).isEqualTo(2);
        assertThat(response.errors()).hasSize(2);
        assertThat(response.errors()).extracting(CsvImportError::rowNumber).containsExactly(1, 2);
    }

    private MockMultipartFile csvFile(String name, String content) {
        return new MockMultipartFile("file", name, "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }

    private InteractionDetailResponse detailResponse(UUID id, String projectName) {
        OffsetDateTime now = OffsetDateTime.parse("2026-06-17T10:00:00Z");
        return new InteractionDetailResponse(
                id, UUID.randomUUID(), "iter", UUID.randomUUID(), "exp",
                UUID.randomUUID(), projectName, "gpt-4o", 100, 50, 150, 1000L, 150.0, null, 0,
                now, now, now, null, null, List.of()
        );
    }
}
