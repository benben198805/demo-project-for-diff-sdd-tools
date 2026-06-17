package com.llmanalytics.domain.import_;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum CsvColumn {
    PROJECT_NAME("project_name", true),
    EXPERIMENT_NAME("experiment_name", true),
    ITERATION_NAME("iteration_name", true),
    MODEL("model", true),
    TOKENS_IN("tokens_in", true),
    TOKENS_OUT("tokens_out", true),
    STARTED_AT("started_at", true),
    ENDED_AT("ended_at", true),
    PROJECT_DESCRIPTION("project_description", false),
    EXPERIMENT_DESCRIPTION("experiment_description", false),
    ITERATION_DESCRIPTION("iteration_description", false),
    PROMPT("prompt", false),
    SOURCE_TYPE("source_type", false),
    TOOLS_CALLED("tools_called", false),
    RESPONSE_METADATA("response_metadata", false);

    private final String headerName;
    private final boolean required;

    CsvColumn(String headerName, boolean required) {
        this.headerName = headerName;
        this.required = required;
    }

    public String headerName() {
        return headerName;
    }

    public boolean required() {
        return required;
    }

    public static Set<String> requiredHeaderNames() {
        return Arrays.stream(values())
                .filter(CsvColumn::required)
                .map(CsvColumn::headerName)
                .collect(Collectors.toSet());
    }
}
