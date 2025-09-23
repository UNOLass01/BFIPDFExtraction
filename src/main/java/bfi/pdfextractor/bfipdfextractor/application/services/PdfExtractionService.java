// File: src/main/java/bfi/pdfextractor/bfipdfextractor/application/services/PdfExtractionService.java
package bfi.pdfextractor.bfipdfextractor.application.services;

import bfi.pdfextractor.bfipdfextractor.application.ports.in.PdfExtractionUseCase;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentExtractor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.ContentSerializer;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableDataPort;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.domain.model.ContentBlock;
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
    private final TableDataPort tableDataPort;

    @Override
    public ExtractionResult extractPDF(MultipartFile pdfFile) throws Exception {
        // 1. Extract content using pure business logic
        DocumentExtractionResult extractionResult = extractContent(pdfFile);

        // 2. Save tables to database if tabular content exists (NEW FUNCTIONALITY)
        if (extractionResult.hasTabularContent()) {
            saveExtractedTablesToDatabase(extractionResult, pdfFile.getOriginalFilename());
        }

        // 3. Serialize based on document type
        byte[] serializedContent = extractionResult.hasTabularContent() ?
                contentSerializer.serializeToCsv(extractionResult) :
                contentSerializer.serializeToText(extractionResult);

        // 4. Get metadata for response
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

    /**
     * Save extracted tables to database (preserves PDF processing logic)
     */
    private void saveExtractedTablesToDatabase(DocumentExtractionResult extractionResult, String originalFilename) {
        try {
            String documentId = generateUniqueDocumentId(originalFilename);
            int tableIndex = 1;

            for (ContentBlock block : extractionResult.getContent()) {
                if (block.hasTableData()) {
                    tableDataPort.saveTableData(
                            documentId,
                            block.getPageNumber(),
                            tableIndex++,
                            block.getTableData()
                    );
                    log.debug("Saved table {} from page {} to database for document {}",
                            tableIndex - 1, block.getPageNumber(), documentId);
                }
            }

            log.info("Saved {} tables to database with unique ID: {}", tableIndex - 1, documentId);

        } catch (Exception e) {
            log.warn("Failed to save tables to database for {}: {}", originalFilename, e.getMessage());
            // Don't fail the extraction if database save fails
        }
    }

    private String generateUniqueDocumentId(String originalFilename) {
        // Generate timestamp in the same format as CSV files: YYYYMMDD_HHMMSS
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
        String timestamp = now.format(formatter);

        // Extract base name from original filename (remove extension)
        String baseName = "content";
        if (originalFilename != null && !originalFilename.isEmpty()) {
            baseName = originalFilename.replaceFirst("\\.[^.]+$", "");
            // Sanitize filename for database usage
            baseName = baseName.replaceAll("[^a-zA-Z0-9_-]", "_");
        }

        return baseName + "_" + timestamp;
    }
}