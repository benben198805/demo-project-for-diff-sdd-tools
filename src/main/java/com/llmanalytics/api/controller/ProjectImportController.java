package com.llmanalytics.api.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/import")
public class ProjectImportController {

    private static final String TEMPLATE_PATH = "samples/project-performance-import-template.csv";
    private static final String TEMPLATE_FILENAME = "project-performance-import-template.csv";

    @GetMapping("/csv-template")
    public ResponseEntity<Resource> downloadCsvTemplate() {
        Resource resource = new ClassPathResource(TEMPLATE_PATH);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + TEMPLATE_FILENAME + "\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(resource);
    }
}
