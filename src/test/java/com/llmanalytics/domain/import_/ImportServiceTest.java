package com.llmanalytics.domain.import_;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.api.dto.InteractionDetailResponse;
import com.llmanalytics.domain.model.ProjectSourceType;
import com.llmanalytics.domain.service.InteractionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportServiceTest {

    @Mock
    private CsvParser csvParser;

    @Mock
    private InteractionService interactionService;

    @InjectMocks
    private ImportService importService;

    @Test
    void importValidSingleRow() throws Exception {
        CsvInteractionRow row = sampleRow(1);
        when(csvParser.parse(any())).thenReturn(java.util.List.of(ParsedCsvRow.success(row)));
        when(interactionService.ingest(any(CreateInteractionRequest.class), eq(ProjectSourceType.OWN)))
                .thenReturn(sampleDetail());

        try (InputStream in = resource("/csv/valid-single-row.csv")) {
            ImportResult result = importService.importCsv(in);

            assertThat(result.importedCount()).isEqualTo(1);
            assertThat(result.failedCount()).isEqualTo(0);
            assertThat(result.errors()).isEmpty();
            verify(interactionService).ingest(any(CreateInteractionRequest.class), eq(ProjectSourceType.OWN));
        }
    }

    @Test
    void headerErrorReturnsZeroImports() throws Exception {
        when(csvParser.parse(any())).thenThrow(new CsvHeaderException("Missing required CSV headers: tokens_out",
                java.util.List.of("tokens_out")));

        try (InputStream in = resource("/csv/missing-header.csv")) {
            ImportResult result = importService.importCsv(in);

            assertThat(result.importedCount()).isEqualTo(0);
            assertThat(result.failedCount()).isEqualTo(1);
            assertThat(result.errors().get(0).rowNumber()).isZero();
            verify(interactionService, never()).ingest(any(), any());
        }
    }

    @Test
    void partialSuccessImportsValidRowOnly() throws Exception {
        CsvInteractionRow valid = sampleRow(1);
        ParsedCsvRow invalid = ParsedCsvRow.error(2, "tokens_in", "Invalid integer value: abc");
        when(csvParser.parse(any())).thenReturn(java.util.List.of(ParsedCsvRow.success(valid), invalid));
        when(interactionService.ingest(any(CreateInteractionRequest.class), eq(ProjectSourceType.OWN)))
                .thenReturn(sampleDetail());

        try (InputStream in = resource("/csv/partial-success.csv")) {
            ImportResult result = importService.importCsv(in);

            assertThat(result.importedCount()).isEqualTo(1);
            assertThat(result.failedCount()).isEqualTo(1);
            assertThat(result.errors().get(0).rowNumber()).isEqualTo(2);
            verify(interactionService).ingest(any(CreateInteractionRequest.class), eq(ProjectSourceType.OWN));
        }
    }

    @Test
    void ingestExceptionBecomesRowError() throws Exception {
        CsvInteractionRow row = sampleRow(1);
        when(csvParser.parse(any())).thenReturn(java.util.List.of(ParsedCsvRow.success(row)));
        when(interactionService.ingest(any(CreateInteractionRequest.class), eq(ProjectSourceType.OWN)))
                .thenThrow(new IllegalArgumentException("ended_at must be >= started_at"));

        try (InputStream in = resource("/csv/valid-single-row.csv")) {
            ImportResult result = importService.importCsv(in);

            assertThat(result.importedCount()).isZero();
            assertThat(result.failedCount()).isEqualTo(1);
            assertThat(result.errors().get(0).message()).contains("ended_at must be >= started_at");
        }
    }

    private CsvInteractionRow sampleRow(int rowNumber) {
        return new CsvInteractionRow(
                rowNumber,
                "Test Project",
                null,
                "Exp1",
                null,
                "iter1",
                null,
                "gpt-4o",
                null,
                100,
                50,
                OffsetDateTime.parse("2026-06-17T10:00:00+00:00"),
                OffsetDateTime.parse("2026-06-17T10:00:02+00:00"),
                ProjectSourceType.OWN,
                null,
                null
        );
    }

    private InteractionDetailResponse sampleDetail() {
        return new InteractionDetailResponse(
                UUID.randomUUID(),
                UUID.randomUUID(), "iter1",
                UUID.randomUUID(), "Exp1",
                UUID.randomUUID(), "Test Project",
                "gpt-4o",
                100, 50, 150,
                2000L, 75.0, null,
                0,
                OffsetDateTime.parse("2026-06-17T10:00:00+00:00"),
                OffsetDateTime.parse("2026-06-17T10:00:02+00:00"),
                OffsetDateTime.now(),
                null,
                null,
                java.util.List.of()
        );
    }

    private InputStream resource(String path) {
        InputStream in = getClass().getResourceAsStream(path);
        assertThat(in).isNotNull();
        return in;
    }
}
