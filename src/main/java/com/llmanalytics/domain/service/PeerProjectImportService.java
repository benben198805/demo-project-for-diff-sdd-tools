package com.llmanalytics.domain.service;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.api.dto.PeerProjectImportError;
import com.llmanalytics.api.dto.PeerProjectImportResponse;
import com.llmanalytics.domain.model.Project;
import com.llmanalytics.domain.repository.ProjectRepository;
import com.llmanalytics.domain.service.exception.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PeerProjectImportService {

    private final PeerProjectCsvParser csvParser;
    private final InteractionService interactionService;
    private final ProjectRepository projectRepository;

    @Transactional
    public PeerProjectImportResponse importCsv(InputStream inputStream, UUID homeProjectId) {
        Project homeProject = resolveHomeProject(homeProjectId);
        PeerProjectCsvParser.ParseResult parseResult = csvParser.parse(inputStream);

        int rowsImported = 0;
        int homeProjectRowsImported = 0;
        List<PeerProjectImportError> errors = new ArrayList<>(parseResult.rowErrors());
        Set<String> projectsAffected = new LinkedHashSet<>();

        for (PeerProjectCsvParser.ParsedRow parsedRow : parseResult.validRows()) {
            CreateInteractionRequest request = resolveRequest(parsedRow.request(), homeProject);
            boolean isHomeRow = homeProject != null
                    && ProjectService.normalise(parsedRow.request().projectName())
                    .equals(homeProject.getNormalisedName());
            try {
                interactionService.ingest(request);
                rowsImported++;
                projectsAffected.add(request.projectName());
                if (isHomeRow) {
                    homeProjectRowsImported++;
                }
            } catch (Exception e) {
                errors.add(new PeerProjectImportError(parsedRow.rowNumber(), e.getMessage()));
            }
        }

        int rowsTotal = parseResult.validRows().size() + parseResult.rowErrors().size();
        int rowsFailed = errors.size();

        return new PeerProjectImportResponse(
                rowsTotal,
                rowsImported,
                rowsFailed,
                homeProjectRowsImported,
                errors,
                List.copyOf(projectsAffected),
                rowsImported
        );
    }

    private Project resolveHomeProject(UUID homeProjectId) {
        if (homeProjectId == null) {
            return null;
        }
        return projectRepository.findById(homeProjectId)
                .orElseThrow(() -> new EntityNotFoundException("Project not found: " + homeProjectId));
    }

    private CreateInteractionRequest resolveRequest(CreateInteractionRequest request, Project homeProject) {
        if (homeProject == null) {
            return request;
        }
        if (!ProjectService.normalise(request.projectName()).equals(homeProject.getNormalisedName())) {
            return request;
        }
        return new CreateInteractionRequest(
                homeProject.getName(),
                homeProject.getDescription(),
                request.experimentName(),
                request.experimentDescription(),
                request.iterationName(),
                request.iterationDescription(),
                request.model(),
                request.prompt(),
                request.responseMetadata(),
                request.tokensIn(),
                request.tokensOut(),
                request.startedAt(),
                request.endedAt(),
                request.toolsCalled()
        );
    }
}
