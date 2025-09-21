package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;

/**
 * Port for serializing extracted content into different output formats.
 * Handles the conversion from domain objects to byte arrays for download.
 */
public interface ContentSerializer {

    /**
     * Serialize extraction result to CSV format for tabular content
     */
    byte[] serializeToCsv(DocumentExtractionResult result);

    /**
     * Serialize extraction result to plain text format for OCR content
     */
    byte[] serializeToText(DocumentExtractionResult result);

    /**
     * Determine the appropriate filename for the serialized content
     */
    String getFilename(DocumentExtractionResult result, String originalFilename);

    /**
     * Determine the appropriate media type for the serialized content
     */
    String getMediaType(DocumentExtractionResult result);
}
