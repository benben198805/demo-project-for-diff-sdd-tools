package com.llmanalytics.api.controller;

import com.llmanalytics.api.SuccessEnvelope;
import com.llmanalytics.api.dto.PeerProjectImportResponse;
import com.llmanalytics.domain.service.PeerProjectImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/peer-projects")
@RequiredArgsConstructor
public class PeerProjectController {

    private final PeerProjectImportService peerProjectImportService;

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SuccessEnvelope<PeerProjectImportResponse> importCsv(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "homeProjectId", required = false) UUID homeProjectId) throws IOException {
        if (file.isEmpty()) {
            throw new IllegalArgumentException("CSV file is required");
        }
        PeerProjectImportResponse response = peerProjectImportService.importCsv(file.getInputStream(), homeProjectId);
        return SuccessEnvelope.of(response);
    }

    @GetMapping("/import-template")
    public ResponseEntity<ClassPathResource> downloadTemplate() {
        ClassPathResource resource = new ClassPathResource("templates/peer-project-import-template.csv");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"peer-project-import-template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(resource);
    }
}
