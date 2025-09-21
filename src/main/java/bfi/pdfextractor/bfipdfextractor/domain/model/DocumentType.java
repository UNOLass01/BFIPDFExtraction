package bfi.pdfextractor.bfipdfextractor.domain.model;

/**
 * Domain enum representing the type of document being processed.
 * Pure domain concept - no infrastructure concerns.
 */
public enum DocumentType {
    NUMERIC("Tabular data with structured tables and numeric content"),
    SCANNED("Text content extracted via OCR processing");

    private final String description;

    DocumentType(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    public boolean isTabular() {
        return this == NUMERIC;
    }

    public boolean requiresOcr() {
        return this == SCANNED;
    }
}
