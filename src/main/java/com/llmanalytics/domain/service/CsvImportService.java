package com.llmanalytics.domain.service;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.api.dto.CsvImportError;
import com.llmanalytics.api.dto.CsvImportResponse;
import com.llmanalytics.api.dto.InteractionDetailResponse;
import com.llmanalytics.domain.service.csv.CsvHeaderValidator;
import com.llmanalytics.domain.service.csv.CsvRowMapper;
import com.llmanalytics.domain.service.csv.CsvRowValidator;
import lombok.RequiredArgsConstructor;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CsvImportService {

    private final CsvHeaderValidator headerValidator;
    private final CsvRowValidator rowValidator;
    private final CsvRowMapper rowMapper;
    private final InteractionService interactionService;
    private final PlatformTransactionManager transactionManager;

    public CsvImportResponse importCsv(MultipartFile file, String defaultProjectName) {
        headerValidator.validateFile(file);

        List<CsvImportError> errors = new ArrayList<>();
        Map<String, Integer> projectCounts = new HashMap<>();
        List<UUID> importedInteractionIds = new ArrayList<>();
        int importedRows = 0;
        int totalRows = 0;

        TransactionTemplate requiresNew = new TransactionTemplate(transactionManager);
        requiresNew.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        CSVFormat format = CSVFormat.DEFAULT.builder()
                .setHeader()
                .setSkipHeaderRecord(true)
                .setIgnoreEmptyLines(true)
                .setTrim(true)
                .build();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8));
             CSVParser parser = new CSVParser(reader, format)) {

            headerValidator.validateHeaders(parser.getHeaderNames());

            List<CSVRecord> records = parser.getRecords();
            headerValidator.validateRowCount(records.size());

            int rowNumber = 1;
            for (CSVRecord record : records) {
                totalRows++;

                OptionalRowResult rowResult = validateAndMap(record, rowNumber, defaultProjectName);
                if (rowResult.error() != null) {
                    errors.add(rowResult.error());
                    rowNumber++;
                    continue;
                }

                try {
                    CreateInteractionRequest request = rowResult.request();
                    InteractionDetailResponse response = requiresNew.execute(status ->
                            interactionService.ingest(request));
                    importedRows++;
                    importedInteractionIds.add(response.id());
                    projectCounts.merge(request.projectName(), 1, Integer::sum);
                } catch (Exception ex) {
                    errors.add(new CsvImportError(rowNumber, null, ex.getMessage()));
                }
                rowNumber++;
            }
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("Failed to parse CSV: " + ex.getMessage());
        }

        return new CsvImportResponse(
                file.getOriginalFilename(),
                totalRows,
                importedRows,
                totalRows - importedRows,
                projectCounts,
                errors,
                importedInteractionIds
        );
    }

    private OptionalRowResult validateAndMap(CSVRecord record, int rowNumber, String defaultProjectName) {
        var validationError = rowValidator.validate(record, rowNumber, defaultProjectName);
        if (validationError.isPresent()) {
            return new OptionalRowResult(null, validationError.get());
        }
        try {
            return new OptionalRowResult(rowMapper.mapRow(record, defaultProjectName), null);
        } catch (Exception ex) {
            return new OptionalRowResult(null, new CsvImportError(rowNumber, null, ex.getMessage()));
        }
    }

    private record OptionalRowResult(CreateInteractionRequest request, CsvImportError error) {}
}
