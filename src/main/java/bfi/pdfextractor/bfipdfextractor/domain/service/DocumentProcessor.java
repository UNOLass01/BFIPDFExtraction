package bfi.pdfextractor.bfipdfextractor.domain.service;

import bfi.pdfextractor.bfipdfextractor.domain.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Domain service that orchestrates document processing operations.
 * Coordinates content classification and domain object creation.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DocumentProcessor {

    private final ContentClassifier contentClassifier;

    /**
     * Main orchestration method - processes raw extraction results into clean domain model.
     * This is the key method that provides architectural value.
     */
    public DocumentExtractionResult processExtractionResult(String rawContent,
                                                           String algorithm,
                                                           String originalFilename,
                                                           Instant startTime) {

        // 1. Classify document type using domain logic
        DocumentType documentType = contentClassifier.classifyDocumentType(rawContent, algorithm);

        // 2. Create content blocks based on classification
        List<ContentBlock> contentBlocks = createContentBlocks(rawContent, documentType);

        // 3. Create processing metadata
        ProcessingMetadata metadata = createProcessingMetadata(startTime, algorithm);

        log.debug("Processed document: type={}, blocks={}", documentType, contentBlocks.size());

        return new DocumentExtractionResult(documentType, contentBlocks, 1, metadata);
    }

    private List<ContentBlock> createContentBlocks(String content, DocumentType documentType) {
        List<ContentBlock> blocks = new ArrayList<>();

        if (content == null || content.trim().isEmpty()) {
            return blocks;
        }

        if (documentType == DocumentType.SCANNED) {
            blocks.add(new ContentBlock.TextContent(content.trim(), 1));
        } else if (contentClassifier.isTabularContent(content)) {
            String[] lines = content.split("\n");
            int rowCount = lines.length;
            int columnCount = estimateColumnCount(lines);
            blocks.add(new ContentBlock.TableContent(content.trim(), 1, rowCount, columnCount));
        } else {
            blocks.add(new ContentBlock.TextContent(content.trim(), 1));
        }

        return blocks;
    }

    private ProcessingMetadata createProcessingMetadata(Instant startTime, String algorithm) {
        Duration processingTime = Duration.between(startTime, Instant.now());
        DocumentId documentId = DocumentId.generate();

        return new ProcessingMetadata(startTime, processingTime, algorithm, documentId.getValue());
    }

    private int estimateColumnCount(String[] lines) {
        if (lines.length == 0) return 0;

        int maxColumns = 0;
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            int columns = line.split(",").length;
            maxColumns = Math.max(maxColumns, columns);
        }

        return maxColumns;
    }
}
