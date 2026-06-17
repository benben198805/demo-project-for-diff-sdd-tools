package com.llmanalytics.domain.import_;

public class CsvParseException extends RuntimeException {

    private final int rowNumber;
    private final String field;

    public CsvParseException(int rowNumber, String field, String message) {
        super(message);
        this.rowNumber = rowNumber;
        this.field = field;
    }

    public int getRowNumber() {
        return rowNumber;
    }

    public String getField() {
        return field;
    }
}
