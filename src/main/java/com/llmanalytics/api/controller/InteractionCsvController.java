package com.llmanalytics.api.controller;

import com.llmanalytics.api.SuccessEnvelope;
import com.llmanalytics.api.dto.CsvImportResponse;
import com.llmanalytics.domain.service.CsvImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/llm-perf-analytics/interaction-csv")
@RequiredArgsConstructor
public class InteractionCsvController {

    private final CsvImportService csvImportService;

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SuccessEnvelope<CsvImportResponse>> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "defaultProjectName", required = false) String defaultProjectName) {
        CsvImportResponse response = csvImportService.importCsv(file, defaultProjectName);
        return ResponseEntity.ok(SuccessEnvelope.of(response));
    }

    @GetMapping("/sample")
    public ResponseEntity<Resource> downloadSample() {
        Resource resource = new ClassPathResource("samples/interaction-import-sample.csv");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"llm-interaction-import-sample.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(resource);
    }
}
