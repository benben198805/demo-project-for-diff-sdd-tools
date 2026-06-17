package com.llmanalytics.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.domain.service.PeerProjectCsvParser;
import com.llmanalytics.domain.service.exception.PeerProjectCsvValidationException;
import com.llmanalytics.domain.service.exception.PeerProjectRowLimitException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PeerProjectCsvParserTest {

    private PeerProjectCsvParser parser;

    @BeforeEach
    void setUp() {
        parser = new PeerProjectCsvParser(new ObjectMapper());
    }

    @Test
    void parse_validRows_returnsRequests() {
        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at,prompt
                My Project,Exp A,Iter 1,gpt-4o,100,50,2026-06-01T09:00:00Z,2026-06-01T09:00:02Z,Hello
                """;

        var result = parser.parse(stream(csv));

        assertThat(result.validRows()).hasSize(1);
        CreateInteractionRequest req = result.validRows().getFirst().request();
        assertThat(req.projectName()).isEqualTo("My Project");
        assertThat(req.model()).isEqualTo("gpt-4o");
        assertThat(req.prompt()).isEqualTo("Hello");
        assertThat(result.rowErrors()).isEmpty();
    }

    @Test
    void parse_missingColumn_throws422() {
        String csv = """
                project_name,experiment_name,iteration_name,tokens_in,tokens_out,started_at,ended_at
                My Project,Exp A,Iter 1,100,50,2026-06-01T09:00:00Z,2026-06-01T09:00:02Z
                """;

        assertThatThrownBy(() -> parser.parse(stream(csv)))
                .isInstanceOf(PeerProjectCsvValidationException.class)
                .hasMessageContaining("model");
    }

    @Test
    void parse_badDate_collectsRowError() {
        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                My Project,Exp A,Iter 1,gpt-4o,100,50,06/01/2026 10:00,2026-06-01T09:00:02Z
                """;

        var result = parser.parse(stream(csv));

        assertThat(result.validRows()).isEmpty();
        assertThat(result.rowErrors()).hasSize(1);
        assertThat(result.rowErrors().getFirst().message()).contains("ISO-8601");
    }

    @Test
    void parse_badToolsJson_collectsRowError() {
        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at,tools_called
                My Project,Exp A,Iter 1,gpt-4o,100,50,2026-06-01T09:00:00Z,2026-06-01T09:00:02Z,not-json
                """;

        var result = parser.parse(stream(csv));

        assertThat(result.validRows()).isEmpty();
        assertThat(result.rowErrors().getFirst().message()).contains("tools_called");
    }

    @Test
    void parse_emptyFile_throws() {
        String csv = "project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at\n";

        assertThatThrownBy(() -> parser.parse(stream(csv)))
                .isInstanceOf(PeerProjectCsvValidationException.class)
                .hasMessageContaining("No data rows");
    }

    @Test
    void parse_overRowLimit_throws413() {
        StringBuilder sb = new StringBuilder(
                "project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at\n");
        OffsetDateTime start = OffsetDateTime.parse("2026-06-01T09:00:00Z");
        for (int i = 0; i < 1001; i++) {
            sb.append("P,E,I,gpt-4o,10,5,").append(start).append(",").append(start.plusSeconds(1)).append("\n");
        }

        assertThatThrownBy(() -> parser.parse(stream(sb.toString())))
                .isInstanceOf(PeerProjectRowLimitException.class);
    }

    @Test
    void parse_utf8BomOnNonMarkableStream_succeeds() {
        String csv = """
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                My Project,Exp A,Iter 1,gpt-4o,100,50,2026-06-01T09:00:00Z,2026-06-01T09:00:02Z
                """;
        byte[] utf8 = csv.getBytes(StandardCharsets.UTF_8);
        byte[] withBom = new byte[utf8.length + 3];
        withBom[0] = (byte) 0xEF;
        withBom[1] = (byte) 0xBB;
        withBom[2] = (byte) 0xBF;
        System.arraycopy(utf8, 0, withBom, 3, utf8.length);

        var result = parser.parse(new NonMarkableInputStream(withBom));

        assertThat(result.validRows()).hasSize(1);
        assertThat(result.validRows().getFirst().request().projectName()).isEqualTo("My Project");
    }

    private static final class NonMarkableInputStream extends InputStream {
        private final byte[] data;
        private int pos;

        NonMarkableInputStream(byte[] data) {
            this.data = data;
        }

        @Override
        public int read() {
            return pos < data.length ? data[pos++] & 0xFF : -1;
        }

        @Override
        public boolean markSupported() {
            return false;
        }
    }

    private ByteArrayInputStream stream(String csv) {
        return new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8));
    }
}
