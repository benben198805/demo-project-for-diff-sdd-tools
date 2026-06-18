package com.llmanalytics.domain.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.*;
import com.llmanalytics.domain.repository.ProjectRepository;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class ProjectImportService {

    private static final Set<String> REQUIRED_COLUMNS = Set.of(
            "project_name", "experiment_name", "iteration_name", "model",
            "tokens_in", "tokens_out", "started_at", "ended_at");

    private final InteractionService interactionService;
    private final ProjectRepository projectRepository;
    private final ObjectMapper objectMapper;

    public ProjectImportService(InteractionService interactionService,
                                ProjectRepository projectRepository,
                                ObjectMapper objectMapper) {
        this.interactionService = interactionService;
        this.projectRepository = projectRepository;
        this.objectMapper = objectMapper;
    }

    public CsvImportResponse importCsv(MultipartFile file) {
        validateUpload(file);

        try (CSVParser parser = buildParser(file)) {
            validateHeaders(parser.getHeaderMap());

            List<CsvImportError> errors = new ArrayList<>();
            Map<String, ProjectStats> projectStats = new LinkedHashMap<>();
            int successCount = 0;
            int failureCount = 0;

            for (CSVRecord record : parser) {
                int rowNumber = (int) record.getRecordNumber();
                String projectName = getValue(record, "project_name");

                Optional<CsvImportError> validationError = validateRow(record, rowNumber);
                if (validationError.isPresent()) {
                    errors.add(validationError.get());
                    failureCount++;
                    trackProjectFailure(projectStats, projectName, rowNumber);
                    continue;
                }

                try {
                    CreateInteractionRequest request = toRequest(record);
                    ensureProjectTracked(projectStats, request.projectName());
                    interactionService.ingest(request);
                    projectStats.get(request.projectName()).rowsImported++;
                    successCount++;
                } catch (Exception ex) {
                    errors.add(new CsvImportError(rowNumber, null, ex.getMessage()));
                    failureCount++;
                    trackProjectFailure(projectStats, projectName, rowNumber);
                }
            }

            int totalRows = successCount + failureCount;
            String message = totalRows == 0 ? "No data rows found in CSV" : null;

            return new CsvImportResponse(
                    totalRows,
                    successCount,
                    failureCount,
                    message,
                    errors,
                    toProjectSummaries(projectStats));
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new IllegalArgumentException("Invalid CSV file: " + ex.getMessage());
        }
    }

    private CSVParser buildParser(MultipartFile file) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();
        return format.parse(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
    }

    private void validateUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSV file is required");
        }
        String filename = file.getOriginalFilename();
        if (filename != null && !filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new IllegalArgumentException("File must be a CSV (.csv)");
        }
    }

    private void validateHeaders(Map<String, Integer> headerMap) {
        if (headerMap == null || headerMap.isEmpty()) {
            throw new IllegalArgumentException("CSV file must include a header row");
        }
        Set<String> normalizedHeaders = new HashSet<>();
        headerMap.keySet().forEach(h -> normalizedHeaders.add(h.trim().toLowerCase(Locale.ROOT)));

        List<String> missing = REQUIRED_COLUMNS.stream()
                .filter(col -> !normalizedHeaders.contains(col))
                .sorted()
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Missing required CSV columns: " + String.join(", ", missing));
        }
    }

    private Optional<CsvImportError> validateRow(CSVRecord record, int rowNumber) {
        for (String column : REQUIRED_COLUMNS) {
            String value = getValue(record, column);
            if (value == null || value.isBlank()) {
                return Optional.of(new CsvImportError(rowNumber, column, column + " is required"));
            }
        }

        try {
            int tokensIn = parseInteger(record, "tokens_in");
            int tokensOut = parseInteger(record, "tokens_out");
            if (tokensIn < 0) {
                return Optional.of(new CsvImportError(rowNumber, "tokens_in", "tokens_in must be >= 0"));
            }
            if (tokensOut < 0) {
                return Optional.of(new CsvImportError(rowNumber, "tokens_out", "tokens_out must be >= 0"));
            }
        } catch (IllegalArgumentException ex) {
            return Optional.of(new CsvImportError(rowNumber, ex.getMessage().contains("tokens_in")
                    ? "tokens_in" : "tokens_out", ex.getMessage()));
        }

        try {
            OffsetDateTime startedAt = parseDateTime(record, "started_at");
            OffsetDateTime endedAt = parseDateTime(record, "ended_at");
            if (endedAt.isBefore(startedAt)) {
                return Optional.of(new CsvImportError(rowNumber, "ended_at", "ended_at must be >= started_at"));
            }
        } catch (IllegalArgumentException ex) {
            String field = "ended_at";
            if (ex.getMessage().contains("started_at")) {
                field = "started_at";
            } else if (ex.getMessage().contains("ended_at")) {
                field = "ended_at";
            }
            return Optional.of(new CsvImportError(rowNumber, field, ex.getMessage()));
        }

        String toolName = getValue(record, "tool_name");
        if (toolName != null && !toolName.isBlank()) {
            try {
                parseJsonObject(record, "tool_input");
                parseJsonObject(record, "tool_output");
            } catch (IllegalArgumentException ex) {
                String field = ex.getMessage().contains("tool_input") ? "tool_input" : "tool_output";
                return Optional.of(new CsvImportError(rowNumber, field, ex.getMessage()));
            }
        }

        return Optional.empty();
    }

    private CreateInteractionRequest toRequest(CSVRecord record) {
        String projectName = getValue(record, "project_name");
        String experimentName = getValue(record, "experiment_name");
        String iterationName = getValue(record, "iteration_name");
        String model = getValue(record, "model");

        List<ToolCallRequest> tools = null;
        String toolName = getValue(record, "tool_name");
        if (toolName != null && !toolName.isBlank()) {
            tools = List.of(new ToolCallRequest(
                    toolName,
                    parseJsonObject(record, "tool_input"),
                    parseJsonObject(record, "tool_output"),
                    null));
        }

        return new CreateInteractionRequest(
                projectName,
                blankToNull(getValue(record, "project_description")),
                experimentName,
                blankToNull(getValue(record, "experiment_description")),
                iterationName,
                blankToNull(getValue(record, "iteration_description")),
                model,
                blankToNull(getValue(record, "prompt")),
                null,
                parseInteger(record, "tokens_in"),
                parseInteger(record, "tokens_out"),
                parseDateTime(record, "started_at"),
                parseDateTime(record, "ended_at"),
                tools);
    }

    private void ensureProjectTracked(Map<String, ProjectStats> projectStats, String projectName) {
        projectStats.computeIfAbsent(projectName, name -> {
            boolean existed = projectRepository
                    .findByNormalisedName(ProjectService.normalise(name))
                    .isPresent();
            return new ProjectStats(name, !existed);
        });
    }

    private void trackProjectFailure(Map<String, ProjectStats> projectStats,
                                     String projectName,
                                     int rowNumber) {
        if (projectName == null || projectName.isBlank()) {
            return;
        }
        ensureProjectTracked(projectStats, projectName);
        projectStats.get(projectName).rowsFailed++;
    }

    private List<CsvImportProjectSummary> toProjectSummaries(Map<String, ProjectStats> projectStats) {
        return projectStats.values().stream()
                .map(stats -> new CsvImportProjectSummary(
                        stats.projectName,
                        stats.created,
                        stats.rowsImported,
                        stats.rowsFailed))
                .toList();
    }

    private String getValue(CSVRecord record, String column) {
        if (!record.isMapped(column)) {
            return null;
        }
        return record.get(column);
    }

    private int parseInteger(CSVRecord record, String column) {
        String value = getValue(record, column);
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(column + " must be a valid integer");
        }
    }

    private OffsetDateTime parseDateTime(CSVRecord record, String column) {
        String value = getValue(record, column);
        try {
            return OffsetDateTime.parse(value.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(column + " must be a valid ISO-8601 datetime");
        }
    }

    private Map<String, Object> parseJsonObject(CSVRecord record, String column) {
        String value = getValue(record, column);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(value, new TypeReference<>() {});
        } catch (IOException ex) {
            throw new IllegalArgumentException(column + " must be valid JSON");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private static final class ProjectStats {
        private final String projectName;
        private final boolean created;
        private int rowsImported;
        private int rowsFailed;

        private ProjectStats(String projectName, boolean created) {
            this.projectName = projectName;
            this.created = created;
        }
    }
}
