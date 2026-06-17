package com.llmanalytics.domain.import_;

import com.llmanalytics.api.dto.CreateInteractionRequest;
import com.llmanalytics.domain.service.InteractionService;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Service
public class ImportService {

    private final CsvParser csvParser;
    private final InteractionService interactionService;

    public ImportService(CsvParser csvParser, InteractionService interactionService) {
        this.csvParser = csvParser;
        this.interactionService = interactionService;
    }

    public ImportResult importCsv(InputStream input) {
        List<ParsedCsvRow> parsedRows;
        try {
            parsedRows = csvParser.parse(input);
        } catch (CsvHeaderException e) {
            return new ImportResult(0, 1, List.of(new ImportRowError(0, null, e.getMessage())));
        } catch (CsvSizeExceededException e) {
            return new ImportResult(0, 1, List.of(new ImportRowError(0, null, e.getMessage())));
        }

        int importedCount = 0;
        int failedCount = 0;
        List<ImportRowError> errors = new ArrayList<>();

        for (ParsedCsvRow parsedRow : parsedRows) {
            if (!parsedRow.isSuccess()) {
                failedCount++;
                errors.add(new ImportRowError(parsedRow.errorRowNumber(), parsedRow.errorField(), parsedRow.errorMessage()));
                continue;
            }

            CsvInteractionRow row = parsedRow.row();
            try {
                CreateInteractionRequest req = row.toCreateInteractionRequest();
                interactionService.ingest(req, row.sourceType());
                importedCount++;
            } catch (Exception e) {
                failedCount++;
                errors.add(new ImportRowError(row.rowNumber(), inferField(e), e.getMessage()));
            }
        }

        return new ImportResult(importedCount, failedCount, errors);
    }

    private String inferField(Exception e) {
        String message = e.getMessage();
        if (message != null && message.contains("ended_at")) {
            return CsvColumn.ENDED_AT.headerName();
        }
        return null;
    }
}
