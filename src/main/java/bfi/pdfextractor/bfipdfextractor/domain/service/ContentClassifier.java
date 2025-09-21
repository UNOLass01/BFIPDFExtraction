package bfi.pdfextractor.bfipdfextractor.domain.service;

import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentType;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

/**
 * Domain service for content classification business logic.
 * Keeps only the essential classification methods that provide architectural value.
 */
@Service
public class ContentClassifier {

    private static final Pattern CSV_PATTERN = Pattern.compile(".*,.*");

    /**
     * Main classification method - determines document type based on algorithm and content.
     */
    public DocumentType classifyDocumentType(String content, String algorithm) {
        if ("OCR".equals(algorithm)) {
            return DocumentType.SCANNED;
        }

        if (algorithm != null && algorithm.contains("Tabula")) {
            return DocumentType.NUMERIC;
        }

        // Fallback: analyze content patterns
        return isTabularContent(content) ? DocumentType.NUMERIC : DocumentType.SCANNED;
    }

    /**
     * Determines if content should be processed as tabular data.
     */
    public boolean isTabularContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            return false;
        }

        String[] lines = content.split("\n");
        if (lines.length < 2) {
            return false; // Need at least 2 rows for a table
        }

        // Check if multiple lines have CSV structure
        int csvLines = 0;
        for (String line : lines) {
            if (CSV_PATTERN.matcher(line).matches()) {
                csvLines++;
            }
        }

        // If more than 60% of lines look like CSV, classify as tabular
        return (double) csvLines / lines.length > 0.6;
    }
}
