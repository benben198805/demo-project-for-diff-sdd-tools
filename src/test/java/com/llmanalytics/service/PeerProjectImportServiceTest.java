package com.llmanalytics.service;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.api.dto.InteractionDetailResponse;
import com.llmanalytics.api.dto.PeerProjectImportError;
import com.llmanalytics.domain.model.Project;
import com.llmanalytics.domain.repository.ProjectRepository;
import com.llmanalytics.domain.service.InteractionService;
import com.llmanalytics.domain.service.PeerProjectCsvParser;
import com.llmanalytics.domain.service.PeerProjectImportService;
import com.llmanalytics.domain.service.exception.PeerProjectRowLimitException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PeerProjectImportServiceTest {

    @Mock
    private PeerProjectCsvParser csvParser;
    @Mock
    private InteractionService interactionService;
    @Mock
    private ProjectRepository projectRepository;

    private PeerProjectImportService service;

    private final UUID homeId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new PeerProjectImportService(csvParser, interactionService, projectRepository);
    }

    @Test
    void importCsv_fullSuccess() {
        CreateInteractionRequest req = sampleRequest("Peer Bot");
        when(csvParser.parse(any())).thenReturn(new PeerProjectCsvParser.ParseResult(
                List.of(new PeerProjectCsvParser.ParsedRow(2, req)), List.of()));

        var response = service.importCsv(new ByteArrayInputStream(new byte[0]), null);

        assertThat(response.rowsImported()).isEqualTo(1);
        assertThat(response.rowsFailed()).isEqualTo(0);
        assertThat(response.homeProjectRowsImported()).isZero();
        assertThat(response.projectsAffected()).containsExactly("Peer Bot");
        verify(interactionService).ingest(req);
    }

    @Test
    void importCsv_partialFailure() {
        CreateInteractionRequest ok = sampleRequest("Peer Bot");
        when(csvParser.parse(any())).thenReturn(new PeerProjectCsvParser.ParseResult(
                List.of(new PeerProjectCsvParser.ParsedRow(2, ok)),
                List.of(new PeerProjectImportError(3, "bad row"))));
        when(interactionService.ingest(ok)).thenReturn(mock(InteractionDetailResponse.class));

        var response = service.importCsv(new ByteArrayInputStream(new byte[0]), null);

        assertThat(response.rowsImported()).isEqualTo(1);
        assertThat(response.rowsFailed()).isEqualTo(1);
    }

    @Test
    void importCsv_homeProjectMerge() {
        Project home = Project.builder()
                .id(homeId)
                .name("My Bot")
                .normalisedName("my bot")
                .description("Home desc")
                .build();
        when(projectRepository.findById(homeId)).thenReturn(Optional.of(home));

        CreateInteractionRequest req = sampleRequest("my bot");
        when(csvParser.parse(any())).thenReturn(new PeerProjectCsvParser.ParseResult(
                List.of(new PeerProjectCsvParser.ParsedRow(2, req)), List.of()));
        when(interactionService.ingest(any())).thenReturn(mock(InteractionDetailResponse.class));

        var response = service.importCsv(new ByteArrayInputStream(new byte[0]), homeId);

        assertThat(response.homeProjectRowsImported()).isEqualTo(1);
        verify(interactionService).ingest(argThat(r ->
                r.projectName().equals("My Bot") && r.projectDescription().equals("Home desc")));
    }

    @Test
    void importCsv_ingestException_countsAsFailure() {
        CreateInteractionRequest req = sampleRequest("Peer Bot");
        when(csvParser.parse(any())).thenReturn(new PeerProjectCsvParser.ParseResult(
                List.of(new PeerProjectCsvParser.ParsedRow(2, req)), List.of()));
        when(interactionService.ingest(req)).thenThrow(new IllegalArgumentException("ended_at must be >= started_at"));

        var response = service.importCsv(new ByteArrayInputStream(new byte[0]), null);

        assertThat(response.rowsImported()).isZero();
        assertThat(response.rowsFailed()).isEqualTo(1);
    }

    @Test
    void importCsv_rowLimitPropagates() {
        when(csvParser.parse(any())).thenThrow(new PeerProjectRowLimitException());

        assertThatThrownBy(() -> service.importCsv(new ByteArrayInputStream(new byte[0]), null))
                .isInstanceOf(PeerProjectRowLimitException.class);
    }

    private CreateInteractionRequest sampleRequest(String projectName) {
        OffsetDateTime start = OffsetDateTime.parse("2026-06-01T09:00:00Z");
        return new CreateInteractionRequest(
                projectName, null,
                "Exp", null,
                "Iter", null,
                "gpt-4o", null, null,
                100, 50,
                start, start.plusSeconds(2),
                null
        );
    }
}
