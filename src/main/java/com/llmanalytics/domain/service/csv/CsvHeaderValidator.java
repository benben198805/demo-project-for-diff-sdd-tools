package com.llmanalytics.domain.service.csv;

import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Component
public class CsvHeaderValidator {

    public static final int MAX_ROWS = 5_000;
    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;

    public static final Set<String> REQUIRED_HEADERS = Set.of(
            "experiment_name",
            "iteration_name",
            "model",
            "tokens_in",
            "tokens_out",
            "started_at",
            "ended_at"
    );

    public void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("CSV file is required");
        }
        String originalName = file.getOriginalFilename();
        if (originalName == null || !originalName.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            throw new IllegalArgumentException("Only .csv files are accepted");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("CSV file exceeds maximum size of 10 MB");
        }
    }

    public void validateHeaders(List<String> headers) {
        if (headers == null || headers.isEmpty()) {
            throw new IllegalArgumentException("CSV contains no header row");
        }

        List<String> normalised = headers.stream()
                .map(h -> h == null ? "" : h.trim().toLowerCase(Locale.ROOT))
                .toList();

        Set<String> seen = new HashSet<>();
        List<String> duplicates = new ArrayList<>();
        for (String header : normalised) {
            if (!header.isEmpty() && !seen.add(header)) {
                duplicates.add(header);
            }
        }
        if (!duplicates.isEmpty()) {
            throw new IllegalArgumentException("Duplicate CSV headers: " + String.join(", ", duplicates));
        }

        List<String> missing = REQUIRED_HEADERS.stream()
                .filter(required -> !seen.contains(required))
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Missing required CSV headers: " + String.join(", ", missing));
        }
    }

    public void validateRowCount(int dataRowCount) {
        if (dataRowCount == 0) {
            throw new IllegalArgumentException("CSV contains no data rows");
        }
        if (dataRowCount > MAX_ROWS) {
            throw new IllegalArgumentException("CSV exceeds maximum of " + MAX_ROWS + " data rows");
        }
    }
}
