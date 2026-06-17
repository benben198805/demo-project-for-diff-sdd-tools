package com.llmanalytics.domain.import_;

import com.llmanalytics.domain.model.ProjectSourceType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvParserTest {

    private final CsvParser parser = new CsvParser(CsvParser.DEFAULT_MAX_FILE_SIZE_BYTES, new com.fasterxml.jackson.databind.ObjectMapper());

    @Test
    void parseValidSingleRow() throws Exception {
        List<ParsedCsvRow> rows = parser.parse(resourceBytes("/csv/valid-single-row.csv"));

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).isSuccess()).isTrue();
        CsvInteractionRow row = rows.get(0).row();
        assertThat(row.tokensIn()).isEqualTo(100);
        assertThat(row.tokensOut()).isEqualTo(50);
        assertThat(row.sourceType()).isEqualTo(ProjectSourceType.OWN);
        assertThat(row.startedAt()).isNotNull();
        assertThat(row.endedAt()).isNotNull();
    }

    @Test
    void rejectMissingRequiredHeader() throws Exception {
        assertThatThrownBy(() -> parser.parse(resourceBytes("/csv/missing-header.csv")))
                .isInstanceOf(CsvHeaderException.class)
                .hasMessageContaining("tokens_out");
    }

    @Test
    void invalidDateProducesRowError() throws Exception {
        List<ParsedCsvRow> rows = parser.parse(resourceBytes("/csv/invalid-dates.csv"));

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).isSuccess()).isFalse();
        assertThat(rows.get(0).errorField()).isEqualTo("started_at");
    }

    @Test
    void stripUtf8BomFromHeader() throws Exception {
        String csv = "\uFEFFproject_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at\n"
                + "P,E,I,m,1,2,2026-06-17T10:00:00+00:00,2026-06-17T10:00:01+00:00\n";
        List<ParsedCsvRow> rows = parser.parse(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).isSuccess()).isTrue();
    }

    private InputStream resourceBytes(String path) throws Exception {
        InputStream in = getClass().getResourceAsStream(path);
        assertThat(in).isNotNull();
        return new ByteArrayInputStream(in.readAllBytes());
    }
}
