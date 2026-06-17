package com.llmanalytics.domain.import_;

public final class ParsedCsvRow {

    private final CsvInteractionRow row;
    private final int errorRowNumber;
    private final String errorField;
    private final String errorMessage;

    private ParsedCsvRow(CsvInteractionRow row, int errorRowNumber, String errorField, String errorMessage) {
        this.row = row;
        this.errorRowNumber = errorRowNumber;
        this.errorField = errorField;
        this.errorMessage = errorMessage;
    }

    public static ParsedCsvRow success(CsvInteractionRow row) {
        return new ParsedCsvRow(row, 0, null, null);
    }

    public static ParsedCsvRow error(int rowNumber, String field, String message) {
        return new ParsedCsvRow(null, rowNumber, field, message);
    }

    public static ParsedCsvRow fromException(CsvParseException ex) {
        return error(ex.getRowNumber(), ex.getField(), ex.getMessage());
    }

    public boolean isSuccess() {
        return row != null;
    }

    public CsvInteractionRow row() {
        return row;
    }

    public int errorRowNumber() {
        return errorRowNumber;
    }

    public String errorField() {
        return errorField;
    }

    public String errorMessage() {
        return errorMessage;
    }
}
