// File: src/main/java/bfi/pdfextractor/bfipdfextractor/application/services/PdfExtractionService.java
package bfi.pdfextractor.bfipdfextractor.application.services;

import bfi.pdfextractor.bfipdfextractor.application.ports.in.PdfExtractionUseCase;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentExtractor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.ContentSerializer;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.application.ports.in.ExtractionResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * Clean application service - only orchestrates business logic through ports.
 * No file handling, no serialization logic, no infrastructure concerns.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class PdfExtractionService implements PdfExtractionUseCase {
    private final DocumentExtractor documentExtractor;
    private final ContentSerializer contentSerializer;

    @Override
    public ExtractionResult extractPDF(MultipartFile pdfFile) throws Exception {
        // 1. Extract content using pure business logic
        DocumentExtractionResult extractionResult = extractContent(pdfFile);

        // 2. Serialize based on document type
        byte[] serializedContent = extractionResult.hasTabularContent() ?
                contentSerializer.serializeToCsv(extractionResult) :
                contentSerializer.serializeToText(extractionResult);

        // 3. Get metadata for response
        String filename = contentSerializer.getFilename(extractionResult, pdfFile.getOriginalFilename());
        String mediaTypeStr = contentSerializer.getMediaType(extractionResult);
        MediaType mediaType = MediaType.valueOf(mediaTypeStr);

        log.info("Processed PDF {} -> {} (type: {})",
                pdfFile.getOriginalFilename(), filename, extractionResult.getType());

        return new ExtractionResult(serializedContent, filename, mediaType);
    }

    @Override
    public DocumentExtractionResult extractContent(MultipartFile pdfFile) throws Exception {
        try {
            byte[] documentContent = pdfFile.getBytes();
            String filename = pdfFile.getOriginalFilename();

            // Use the domain-focused DocumentExtractor interface
            return documentExtractor.extractContent(documentContent, filename);

        } catch (Exception e) {
            log.error("Failed to extract content from PDF: {}", pdfFile.getOriginalFilename(), e);
            throw e;
        }
    }
}