package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;

/**
 * Port for extracting structured content from documents.
 * Domain-focused interface - no infrastructure concerns.
 */
public interface DocumentExtractor {
    /**
     * Extract content from a document.
     * @param documentContent The raw document bytes
     * @param filename The original document filename for context
     * @return Domain result containing extracted content
     */
    DocumentExtractionResult extractContent(byte[] documentContent, String filename);
}
