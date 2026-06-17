package com.llmanalytics.domain.service.csv;

import com.llmanalytics.api.dto.CsvImportError;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Optional;

@Component
public class CsvRowValidator {

    public Optional<CsvImportError> validate(CSVRecord record, int rowNumber, String defaultProjectName) {
        String projectName = firstNonBlank(record, "project_name");
        if (projectName == null) {
            projectName = trimToNull(defaultProjectName);
        }
        if (projectName == null || projectName.isBlank()) {
            return Optional.of(new CsvImportError(rowNumber, "project_name", "Project name is required"));
        }
        if (projectName.length() > 255) {
            return Optional.of(new CsvImportError(rowNumber, "project_name", "project_name exceeds maximum length"));
        }

        Optional<CsvImportError> experimentError = requireField(record, rowNumber, "experiment_name", 255);
        if (experimentError.isPresent()) {
            return experimentError;
        }

        Optional<CsvImportError> iterationError = requireField(record, rowNumber, "iteration_name", 255);
        if (iterationError.isPresent()) {
            return iterationError;
        }

        Optional<CsvImportError> modelError = requireField(record, rowNumber, "model", 100);
        if (modelError.isPresent()) {
            return modelError;
        }

        Optional<CsvImportError> tokensInError = validateNonNegativeInteger(record, rowNumber, "tokens_in");
        if (tokensInError.isPresent()) {
            return tokensInError;
        }

        Optional<CsvImportError> tokensOutError = validateNonNegativeInteger(record, rowNumber, "tokens_out");
        if (tokensOutError.isPresent()) {
            return tokensOutError;
        }

        Optional<OffsetDateTime> startedAt = parseTimestamp(record, rowNumber, "started_at");
        if (startedAt.isEmpty()) {
            return Optional.of(new CsvImportError(rowNumber, "started_at", "started_at must be ISO 8601 format",
                    rawValue(record, "started_at")));
        }

        Optional<OffsetDateTime> endedAt = parseTimestamp(record, rowNumber, "ended_at");
        if (endedAt.isEmpty()) {
            return Optional.of(new CsvImportError(rowNumber, "ended_at", "ended_at must be ISO 8601 format",
                    rawValue(record, "ended_at")));
        }

        if (endedAt.get().isBefore(startedAt.get())) {
            return Optional.of(new CsvImportError(rowNumber, "ended_at",
                    "ended_at must be on or after started_at"));
        }

        String toolsCalled = rawValue(record, "tools_called");
        if (toolsCalled != null && !toolsCalled.isBlank()) {
            try {
                CsvRowMapper.validateToolsCalledJson(toolsCalled);
            } catch (IllegalArgumentException ex) {
                return Optional.of(new CsvImportError(rowNumber, "tools_called", ex.getMessage(), toolsCalled));
            }
        }

        return Optional.empty();
    }

    private Optional<CsvImportError> requireField(CSVRecord record, int rowNumber, String field, int maxLength) {
        String value = rawValue(record, field);
        if (value == null || value.isBlank()) {
            return Optional.of(new CsvImportError(rowNumber, field, field + " is required"));
        }
        if (value.length() > maxLength) {
            return Optional.of(new CsvImportError(rowNumber, field, field + " exceeds maximum length"));
        }
        return Optional.empty();
    }

    private Optional<CsvImportError> validateNonNegativeInteger(CSVRecord record, int rowNumber, String field) {
        String value = rawValue(record, field);
        if (value == null || value.isBlank()) {
            return Optional.of(new CsvImportError(rowNumber, field, field + " is required"));
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < 0) {
                return Optional.of(new CsvImportError(rowNumber, field, field + " must be ≥ 0", value));
            }
        } catch (NumberFormatException ex) {
            return Optional.of(new CsvImportError(rowNumber, field, field + " must be a non-negative integer", value));
        }
        return Optional.empty();
    }

    private Optional<OffsetDateTime> parseTimestamp(CSVRecord record, int rowNumber, String field) {
        String value = rawValue(record, field);
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(OffsetDateTime.parse(value.trim()));
        } catch (DateTimeParseException ex) {
            return Optional.empty();
        }
    }

    private String rawValue(CSVRecord record, String header) {
        if (!record.isMapped(header)) {
            return null;
        }
        return record.get(header);
    }

    private String firstNonBlank(CSVRecord record, String header) {
        return trimToNull(rawValue(record, header));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
