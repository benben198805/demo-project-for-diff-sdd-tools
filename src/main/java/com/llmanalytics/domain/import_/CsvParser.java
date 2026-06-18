package com.llmanalytics.domain.import_;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.ToolCallRequest;
import com.llmanalytics.domain.model.ProjectSourceType;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class CsvParser {

    public static final long DEFAULT_MAX_FILE_SIZE_BYTES = 10_485_760L;

    private final ObjectMapper objectMapper;
    private final long maxFileSizeBytes;

    @Autowired
    public CsvParser(@Value("${app.import.max-file-size-bytes:10485760}") long maxFileSizeBytes) {
        this.objectMapper = new ObjectMapper();
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    CsvParser(long maxFileSizeBytes, ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    public List<ParsedCsvRow> parse(InputStream input) {
        try (Reader reader = new InputStreamReader(new BoundedInputStream(input, maxFileSizeBytes), StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder()
                     .setHeader()
                     .setSkipHeaderRecord(true)
                     .setIgnoreHeaderCase(true)
                     .setTrim(true)
                     .get()
                     .parse(reader)) {

            validateHeaders(parser.getHeaderMap());

            List<ParsedCsvRow> rows = new ArrayList<>();
            int rowNumber = 0;
            for (CSVRecord record : parser) {
                rowNumber++;
                rows.add(parseRecord(record, rowNumber));
            }
            return rows;
        } catch (CsvHeaderException | CsvSizeExceededException e) {
            throw e;
        } catch (IOException e) {
            throw new CsvHeaderException("Failed to read CSV: " + e.getMessage(), List.of());
        }
    }

    private void validateHeaders(Map<String, Integer> headerMap) {
        Set<String> normalizedHeaders = headerMap.keySet().stream()
                .map(this::normalizeHeader)
                .collect(Collectors.toSet());

        List<String> missing = CsvColumn.requiredHeaderNames().stream()
                .filter(required -> !normalizedHeaders.contains(required))
                .sorted()
                .toList();

        if (!missing.isEmpty()) {
            throw new CsvHeaderException(
                    "Missing required CSV headers: " + String.join(", ", missing),
                    missing
            );
        }
    }

    private ParsedCsvRow parseRecord(CSVRecord record, int rowNumber) {
        try {
            Map<String, String> values = new HashMap<>();
            for (String header : record.toMap().keySet()) {
                values.put(normalizeHeader(header), blankToNull(record.get(header)));
            }

            String projectName = require(values, CsvColumn.PROJECT_NAME, rowNumber);
            String experimentName = require(values, CsvColumn.EXPERIMENT_NAME, rowNumber);
            String iterationName = require(values, CsvColumn.ITERATION_NAME, rowNumber);
            String model = require(values, CsvColumn.MODEL, rowNumber);
            Integer tokensIn = parseInteger(values.get(CsvColumn.TOKENS_IN.headerName()), CsvColumn.TOKENS_IN.headerName(), rowNumber);
            Integer tokensOut = parseInteger(values.get(CsvColumn.TOKENS_OUT.headerName()), CsvColumn.TOKENS_OUT.headerName(), rowNumber);
            OffsetDateTime startedAt = parseDateTime(values.get(CsvColumn.STARTED_AT.headerName()), CsvColumn.STARTED_AT.headerName(), rowNumber);
            OffsetDateTime endedAt = parseDateTime(values.get(CsvColumn.ENDED_AT.headerName()), CsvColumn.ENDED_AT.headerName(), rowNumber);

            ProjectSourceType sourceType = CsvInteractionRow.parseSourceType(
                    values.get(CsvColumn.SOURCE_TYPE.headerName()), rowNumber);

            List<ToolCallRequest> toolsCalled = parseToolsCalled(values.get(CsvColumn.TOOLS_CALLED.headerName()), rowNumber);
            Map<String, Object> responseMetadata = parseResponseMetadata(values.get(CsvColumn.RESPONSE_METADATA.headerName()), rowNumber);

            CsvInteractionRow row = new CsvInteractionRow(
                    rowNumber,
                    projectName,
                    values.get(CsvColumn.PROJECT_DESCRIPTION.headerName()),
                    experimentName,
                    values.get(CsvColumn.EXPERIMENT_DESCRIPTION.headerName()),
                    iterationName,
                    values.get(CsvColumn.ITERATION_DESCRIPTION.headerName()),
                    model,
                    values.get(CsvColumn.PROMPT.headerName()),
                    tokensIn,
                    tokensOut,
                    startedAt,
                    endedAt,
                    sourceType,
                    toolsCalled,
                    responseMetadata
            );
            return ParsedCsvRow.success(row);
        } catch (CsvParseException e) {
            return ParsedCsvRow.fromException(e);
        }
    }

    private String require(Map<String, String> values, CsvColumn column, int rowNumber) {
        String value = values.get(column.headerName());
        if (value == null || value.isBlank()) {
            throw new CsvParseException(rowNumber, column.headerName(), "Required field is missing or blank");
        }
        return value;
    }

    private Integer parseInteger(String raw, String field, int rowNumber) {
        if (raw == null || raw.isBlank()) {
            throw new CsvParseException(rowNumber, field, "Required field is missing or blank");
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new CsvParseException(rowNumber, field, "Invalid integer value: " + raw);
        }
    }

    private OffsetDateTime parseDateTime(String raw, String field, int rowNumber) {
        if (raw == null || raw.isBlank()) {
            throw new CsvParseException(rowNumber, field, "Required field is missing or blank");
        }
        try {
            return OffsetDateTime.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new CsvParseException(rowNumber, field, "Invalid ISO-8601 timestamp: " + raw);
        }
    }

    private List<ToolCallRequest> parseToolsCalled(String raw, int rowNumber) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<List<ToolCallRequest>>() {});
        } catch (JsonProcessingException e) {
            throw new CsvParseException(rowNumber, CsvColumn.TOOLS_CALLED.headerName(), "Invalid JSON for tools_called: " + e.getOriginalMessage());
        }
    }

    private Map<String, Object> parseResponseMetadata(String raw, int rowNumber) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
        } catch (JsonProcessingException e) {
            throw new CsvParseException(rowNumber, CsvColumn.RESPONSE_METADATA.headerName(), "Invalid JSON for response_metadata: " + e.getOriginalMessage());
        }
    }

    private String normalizeHeader(String header) {
        if (header == null) {
            return "";
        }
        String normalized = header.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith("\uFEFF")) {
            normalized = normalized.substring(1);
        }
        return normalized;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class BoundedInputStream extends InputStream {

        private final InputStream delegate;
        private final long maxBytes;
        private long readBytes;

        private BoundedInputStream(InputStream delegate, long maxBytes) {
            this.delegate = delegate;
            this.maxBytes = maxBytes;
        }

        @Override
        public int read() throws IOException {
            int value = delegate.read();
            if (value >= 0) {
                increment(1);
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            int read = delegate.read(buffer, offset, length);
            if (read > 0) {
                increment(read);
            }
            return read;
        }

        private void increment(int count) {
            readBytes += count;
            if (readBytes > maxBytes) {
                throw new CsvSizeExceededException(maxBytes);
            }
        }
    }
}
