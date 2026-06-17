package com.llmanalytics.domain.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.api.dto.PeerProjectImportError;
import com.llmanalytics.api.dto.ToolCallRequest;
import com.llmanalytics.domain.service.exception.PeerProjectCsvValidationException;
import com.llmanalytics.domain.service.exception.PeerProjectRowLimitException;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class PeerProjectCsvParser {

    static final List<String> REQUIRED_COLUMNS = List.of(
            "project_name", "experiment_name", "iteration_name", "model",
            "tokens_in", "tokens_out", "started_at", "ended_at"
    );

    private final ObjectMapper objectMapper;

    public record ParsedRow(int rowNumber, CreateInteractionRequest request) {}

    public record ParseResult(
            List<ParsedRow> validRows,
            List<PeerProjectImportError> rowErrors
    ) {}

    public ParseResult parse(InputStream inputStream) {
        try (InputStreamReader reader = new InputStreamReader(stripBom(inputStream), StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreEmptyLines(true)
                     .setTrim(true)
                     .build()
                     .parse(reader)) {

            validateHeaders(parser.getHeaderMap().keySet());

            List<ParsedRow> validRows = new ArrayList<>();
            List<PeerProjectImportError> rowErrors = new ArrayList<>();
            int dataRowCount = 0;

            for (CSVRecord record : parser) {
                dataRowCount++;
                if (dataRowCount > PeerProjectRowLimitException.MAX_ROWS) {
                    throw new PeerProjectRowLimitException();
                }
                int rowNumber = dataRowCount + 1; // account for header row
                try {
                    validRows.add(new ParsedRow(rowNumber, toRequest(record)));
                } catch (Exception e) {
                    rowErrors.add(new PeerProjectImportError(rowNumber, e.getMessage()));
                }
            }

            if (dataRowCount == 0) {
                throw new PeerProjectCsvValidationException("No data rows to import");
            }

            return new ParseResult(validRows, rowErrors);
        } catch (PeerProjectRowLimitException | PeerProjectCsvValidationException e) {
            throw e;
        } catch (IOException e) {
            throw new PeerProjectCsvValidationException("Failed to read CSV: " + e.getMessage());
        }
    }

    private void validateHeaders(Set<String> headers) {
        Set<String> normalised = headers.stream()
                .map(h -> h.trim().toLowerCase())
                .collect(Collectors.toSet());
        List<String> missing = REQUIRED_COLUMNS.stream()
                .filter(col -> !normalised.contains(col))
                .toList();
        if (!missing.isEmpty()) {
            throw new PeerProjectCsvValidationException(missing);
        }
    }

    private CreateInteractionRequest toRequest(CSVRecord record) {
        String projectName = require(record, "project_name");
        String experimentName = require(record, "experiment_name");
        String iterationName = require(record, "iteration_name");
        String model = require(record, "model");
        int tokensIn = parseInt(require(record, "tokens_in"), "tokens_in");
        int tokensOut = parseInt(require(record, "tokens_out"), "tokens_out");
        if (tokensIn < 0) {
            throw new IllegalArgumentException("tokens_in must be >= 0");
        }
        if (tokensOut < 0) {
            throw new IllegalArgumentException("tokens_out must be >= 0");
        }
        OffsetDateTime startedAt = parseDate(require(record, "started_at"));
        OffsetDateTime endedAt = parseDate(require(record, "ended_at"));

        return new CreateInteractionRequest(
                projectName,
                optional(record, "project_description"),
                experimentName,
                optional(record, "experiment_description"),
                iterationName,
                optional(record, "iteration_description"),
                model,
                optional(record, "prompt"),
                null,
                tokensIn,
                tokensOut,
                startedAt,
                endedAt,
                parseToolsCalled(optional(record, "tools_called"))
        );
    }

    private List<ToolCallRequest> parseToolsCalled(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            List<ToolCallRequest> tools = objectMapper.readValue(json, new TypeReference<>() {});
            if (tools == null || tools.isEmpty()) {
                return null;
            }
            return tools;
        } catch (Exception e) {
            throw new IllegalArgumentException("tools_called must be a valid JSON array: " + e.getMessage());
        }
    }

    private String require(CSVRecord record, String column) {
        String value = getField(record, column);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(column + " is required");
        }
        return value.trim();
    }

    private String optional(CSVRecord record, String column) {
        String value = getField(record, column);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String getField(CSVRecord record, String column) {
        for (String header : record.getParser().getHeaderNames()) {
            if (header.equalsIgnoreCase(column)) {
                return record.get(header);
            }
        }
        return null;
    }

    private int parseInt(String value, String field) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " must be an integer");
        }
    }

    private OffsetDateTime parseDate(String value) {
        try {
            return OffsetDateTime.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Dates must be ISO-8601 format (e.g. 2026-06-01T10:00:00Z)");
        }
    }

    private InputStream stripBom(InputStream inputStream) throws IOException {
        byte[] bytes = inputStream.readAllBytes();
        if (bytes.length >= 3
                && bytes[0] == (byte) 0xEF
                && bytes[1] == (byte) 0xBB
                && bytes[2] == (byte) 0xBF) {
            return new ByteArrayInputStream(bytes, 3, bytes.length - 3);
        }
        return new ByteArrayInputStream(bytes);
    }
}
