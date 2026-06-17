package com.llmanalytics.service.csv;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.domain.service.csv.CsvRowMapper;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvRowMapperTest {

    private CsvRowMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new CsvRowMapper();
    }

    @Test
    void mapRow_rowProjectNameOverridesDefault() throws Exception {
        CSVRecord record = firstRecord("""
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Row Project,Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                """);

        CreateInteractionRequest request = mapper.mapRow(record, "Default Project");

        assertThat(request.projectName()).isEqualTo("Row Project");
    }

    @Test
    void mapRow_usesDefaultProjectNameWhenRowBlank() throws Exception {
        CSVRecord record = firstRecord("""
                project_name,experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                ,Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                """);

        CreateInteractionRequest request = mapper.mapRow(record, "Default Project");

        assertThat(request.projectName()).isEqualTo("Default Project");
    }

    @Test
    void mapRow_parsesToolsCalledJson() throws Exception {
        CSVRecord record = firstRecord("""
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at,tools_called
                Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z,"[{""tool_name"":""search"",""input_arguments"":{""q"":""x""},""output"":{""hits"":1}}]"
                """);

        CreateInteractionRequest request = mapper.mapRow(record, "My Project");

        assertThat(request.toolsCalled()).hasSize(1);
        assertThat(request.toolsCalled().get(0).toolName()).isEqualTo("search");
    }

    @Test
    void validateToolsCalledJson_malformed_throws() {
        assertThatThrownBy(() -> CsvRowMapper.validateToolsCalledJson("{not-json}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("valid JSON array");
    }

    private CSVRecord firstRecord(String csv) throws Exception {
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .build()
                .parse(new StringReader(csv))) {
            List<CSVRecord> records = parser.getRecords();
            assertThat(records).isNotEmpty();
            return records.get(0);
        }
    }
}
