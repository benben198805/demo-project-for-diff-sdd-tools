package com.llmanalytics.api.controller;

import com.llmanalytics.api.SuccessEnvelope;
import com.llmanalytics.api.dto.CsvImportResponse;
import com.llmanalytics.domain.service.ProjectImportService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/projects/import")
public class ProjectImportController {

    private static final String TEMPLATE_PATH = "samples/project-performance-import-template.csv";
    private static final String TEMPLATE_FILENAME = "project-performance-import-template.csv";

    private final ProjectImportService projectImportService;

    public ProjectImportController(ProjectImportService projectImportService) {
        this.projectImportService = projectImportService;
    }

    @GetMapping("/csv-template")
    public ResponseEntity<Resource> downloadCsvTemplate() {
        Resource resource = new ClassPathResource(TEMPLATE_PATH);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + TEMPLATE_FILENAME + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(resource);
    }

    @PostMapping(value = "/csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SuccessEnvelope<CsvImportResponse> importCsv(@RequestParam("file") MultipartFile file) {
        return SuccessEnvelope.of(projectImportService.importCsv(file));
    }
}
