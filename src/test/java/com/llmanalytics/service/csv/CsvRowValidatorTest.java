package com.llmanalytics.service.csv;

import com.llmanalytics.api.dto.CsvImportError;
import com.llmanalytics.domain.service.csv.CsvRowValidator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class CsvRowValidatorTest {

    private CsvRowValidator validator;

    @BeforeEach
    void setUp() {
        validator = new CsvRowValidator();
    }

    @Test
    void validate_missingProjectNameWithoutDefault_returnsError() throws Exception {
        CSVRecord record = firstRecord("""
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                """);

        Optional<CsvImportError> error = validator.validate(record, 1, null);

        assertThat(error).isPresent();
        assertThat(error.get().message()).contains("Project name is required");
    }

    @Test
    void validate_invalidTimestamp_returnsError() throws Exception {
        CSVRecord record = firstRecord("""
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Exp,Iter,gpt-4o,100,50,not-a-date,2026-06-17T10:00:01Z
                """);

        Optional<CsvImportError> error = validator.validate(record, 2, "My Project");

        assertThat(error).isPresent();
        assertThat(error.get().field()).isEqualTo("started_at");
    }

    @Test
    void validate_endedBeforeStarted_returnsError() throws Exception {
        CSVRecord record = firstRecord("""
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:05Z,2026-06-17T10:00:01Z
                """);

        Optional<CsvImportError> error = validator.validate(record, 3, "My Project");

        assertThat(error).isPresent();
        assertThat(error.get().message()).contains("ended_at must be on or after started_at");
    }

    @Test
    void validate_malformedToolsCalled_returnsError() throws Exception {
        CSVRecord record = firstRecord("""
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at,tools_called
                Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z,{bad}
                """);

        Optional<CsvImportError> error = validator.validate(record, 4, "My Project");

        assertThat(error).isPresent();
        assertThat(error.get().field()).isEqualTo("tools_called");
    }

    @Test
    void validate_validRow_returnsEmpty() throws Exception {
        CSVRecord record = firstRecord("""
                experiment_name,iteration_name,model,tokens_in,tokens_out,started_at,ended_at
                Exp,Iter,gpt-4o,100,50,2026-06-17T10:00:00Z,2026-06-17T10:00:01Z
                """);

        Optional<CsvImportError> error = validator.validate(record, 1, "My Project");

        assertThat(error).isEmpty();
    }

    private CSVRecord firstRecord(String csv) throws Exception {
        try (CSVParser parser = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setTrim(true)
                .build()
                .parse(new java.io.StringReader(csv))) {
            List<CSVRecord> records = parser.getRecords();
            return records.get(0);
        }
    }
}
