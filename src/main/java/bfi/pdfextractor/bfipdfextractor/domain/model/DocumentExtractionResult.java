package bfi.pdfextractor.bfipdfextractor.domain.model;

import java.util.List;

/**
 * Pure domain result representing the complete extraction from a document.
 * Contains ONLY business concepts - NO infrastructure concerns.
 */
public final class DocumentExtractionResult {
    private final DocumentType type;
    private final List<ContentBlock> content;
    private final int pageCount;
    private final ProcessingMetadata metadata;

    public DocumentExtractionResult(DocumentType type,
                                   List<ContentBlock> content,
                                   int pageCount,
                                   ProcessingMetadata metadata) {
        this.type = type;
        this.content = content;
        this.pageCount = pageCount;
        this.metadata = metadata;
    }

    // Business methods only
    public DocumentType getType() {
        return type;
    }

    public List<ContentBlock> getContent() {
        return content;
    }

    public int getPageCount() {
        return pageCount;
    }

    public ProcessingMetadata getMetadata() {
        return metadata;
    }

    // Domain business logic
    public boolean hasTabularContent() {
        return type.isTabular();
    }

    public boolean hasTextContent() {
        return type.requiresOcr();
    }

    public boolean isValidExtraction() {
        return !content.isEmpty() && pageCount > 0;
    }

    public long getTableCount() {
        return content.stream()
                .filter(block -> block.getType() == ContentBlock.ContentType.TABLE)
                .count();
    }

    public long getTextBlockCount() {
        return content.stream()
                .filter(block -> block.getType() == ContentBlock.ContentType.TEXT)
                .count();
    }
}
