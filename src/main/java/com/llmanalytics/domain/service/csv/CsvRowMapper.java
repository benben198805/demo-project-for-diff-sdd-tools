package com.llmanalytics.domain.service.csv;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.api.dto.ToolCallRequest;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class CsvRowMapper {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public CreateInteractionRequest mapRow(CSVRecord record, String defaultProjectName) {
        String projectName = firstNonBlank(record, "project_name");
        if (projectName == null) {
            projectName = trimToNull(defaultProjectName);
        }

        String experimentName = require(record, "experiment_name");
        String iterationName = require(record, "iteration_name");
        String model = require(record, "model");
        int tokensIn = Integer.parseInt(require(record, "tokens_in").trim());
        int tokensOut = Integer.parseInt(require(record, "tokens_out").trim());
        OffsetDateTime startedAt = OffsetDateTime.parse(require(record, "started_at").trim());
        OffsetDateTime endedAt = OffsetDateTime.parse(require(record, "ended_at").trim());

        String prompt = optional(record, "prompt");
        String projectDescription = optional(record, "project_description");
        String experimentDescription = optional(record, "experiment_description");
        String iterationDescription = optional(record, "iteration_description");
        List<ToolCallRequest> toolsCalled = parseToolsCalled(optional(record, "tools_called"));

        return new CreateInteractionRequest(
                projectName,
                projectDescription,
                experimentName,
                experimentDescription,
                iterationName,
                iterationDescription,
                model,
                prompt,
                null,
                tokensIn,
                tokensOut,
                startedAt,
                endedAt,
                toolsCalled
        );
    }

    public static void validateToolsCalledJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        try {
            ObjectMapper mapper = new ObjectMapper();
            JsonNode node = mapper.readTree(raw);
            if (!node.isArray()) {
                throw new IllegalArgumentException("tools_called must be a valid JSON array");
            }
            for (JsonNode item : node) {
                if (!item.isObject()) {
                    throw new IllegalArgumentException("tools_called must be a valid JSON array");
                }
                JsonNode toolName = item.get("tool_name");
                if (toolName == null) {
                    toolName = item.get("toolName");
                }
                if (toolName == null || toolName.asText().isBlank()) {
                    throw new IllegalArgumentException("tools_called must be a valid JSON array");
                }
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("tools_called must be a valid JSON array");
        }
    }

    private List<ToolCallRequest> parseToolsCalled(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        validateToolsCalledJson(raw);
        try {
            JsonNode array = objectMapper.readTree(raw);
            List<ToolCallRequest> tools = new ArrayList<>();
            for (JsonNode item : array) {
                String toolName = textField(item, "tool_name", "toolName");
                Map<String, Object> inputArguments = readMap(item.get("input_arguments"));
                if (inputArguments == null) {
                    inputArguments = readMap(item.get("inputArguments"));
                }
                Map<String, Object> output = readMap(item.get("output"));
                OffsetDateTime calledAt = null;
                JsonNode calledAtNode = item.get("called_at");
                if (calledAtNode == null) {
                    calledAtNode = item.get("calledAt");
                }
                if (calledAtNode != null && !calledAtNode.isNull()) {
                    calledAt = OffsetDateTime.parse(calledAtNode.asText());
                }
                tools.add(new ToolCallRequest(toolName, inputArguments, output, calledAt));
            }
            return tools.isEmpty() ? null : tools;
        } catch (Exception ex) {
            throw new IllegalArgumentException("tools_called must be a valid JSON array");
        }
    }

    private Map<String, Object> readMap(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        return objectMapper.convertValue(node, new TypeReference<>() {});
    }

    private String textField(JsonNode node, String... names) {
        for (String name : names) {
            JsonNode value = node.get(name);
            if (value != null && !value.isNull()) {
                return value.asText();
            }
        }
        return null;
    }

    private String require(CSVRecord record, String header) {
        String value = rawValue(record, header);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(header + " is required");
        }
        return value;
    }

    private String optional(CSVRecord record, String header) {
        return trimToNull(rawValue(record, header));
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
