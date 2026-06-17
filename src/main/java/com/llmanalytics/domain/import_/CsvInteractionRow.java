package com.llmanalytics.domain.import_;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.api.dto.ToolCallRequest;
import com.llmanalytics.domain.model.ProjectSourceType;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

public record CsvInteractionRow(
        int rowNumber,
        String projectName,
        String projectDescription,
        String experimentName,
        String experimentDescription,
        String iterationName,
        String iterationDescription,
        String model,
        String prompt,
        Integer tokensIn,
        Integer tokensOut,
        OffsetDateTime startedAt,
        OffsetDateTime endedAt,
        ProjectSourceType sourceType,
        List<ToolCallRequest> toolsCalled,
        Map<String, Object> responseMetadata
) {

    public static ProjectSourceType parseSourceType(String raw, int rowNumber) {
        if (raw == null || raw.isBlank()) {
            return ProjectSourceType.OWN;
        }
        return switch (raw.trim().toLowerCase()) {
            case "own" -> ProjectSourceType.OWN;
            case "external", "benchmark" -> ProjectSourceType.EXTERNAL;
            default -> throw new CsvParseException(rowNumber, CsvColumn.SOURCE_TYPE.headerName(),
                    "Invalid source_type value: " + raw);
        };
    }

    public CreateInteractionRequest toCreateInteractionRequest() {
        return new CreateInteractionRequest(
                projectName,
                blankToNull(projectDescription),
                experimentName,
                blankToNull(experimentDescription),
                iterationName,
                blankToNull(iterationDescription),
                model,
                blankToNull(prompt),
                responseMetadata,
                tokensIn,
                tokensOut,
                startedAt,
                endedAt,
                toolsCalled
        );
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
