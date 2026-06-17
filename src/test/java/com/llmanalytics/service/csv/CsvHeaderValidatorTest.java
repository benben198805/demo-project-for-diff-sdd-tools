package com.llmanalytics.service.csv;

import com.llmanalytics.domain.service.csv.CsvHeaderValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CsvHeaderValidatorTest {

    private CsvHeaderValidator validator;

    @BeforeEach
    void setUp() {
        validator = new CsvHeaderValidator();
    }

    @Test
    void validateHeaders_missingRequired_throws() {
        assertThatThrownBy(() -> validator.validateHeaders(List.of("experiment_name", "model")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Missing required CSV headers");
    }

    @Test
    void validateHeaders_duplicateHeaders_throws() {
        List<String> headers = List.of(
                "experiment_name", "experiment_name", "iteration_name", "model",
                "tokens_in", "tokens_out", "started_at", "ended_at"
        );
        assertThatThrownBy(() -> validator.validateHeaders(headers))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate CSV headers");
    }

    @Test
    void validateRowCount_exceedsLimit_throws() {
        assertThatThrownBy(() -> validator.validateRowCount(CsvHeaderValidator.MAX_ROWS + 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("maximum of 5000");
    }

    @Test
    void validateRowCount_zeroRows_throws() {
        assertThatThrownBy(() -> validator.validateRowCount(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no data rows");
    }

    @Test
    void validateFile_nonCsvExtension_throws() {
        MockMultipartFile file = new MockMultipartFile("file", "data.txt", "text/plain", "x".getBytes());
        assertThatThrownBy(() -> validator.validateFile(file))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(".csv");
    }

    @Test
    void validateFile_validCsv_passes() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "data.csv", "text/csv", "header".getBytes(StandardCharsets.UTF_8));
        assertThatCode(() -> validator.validateFile(file)).doesNotThrowAnyException();
    }
}
