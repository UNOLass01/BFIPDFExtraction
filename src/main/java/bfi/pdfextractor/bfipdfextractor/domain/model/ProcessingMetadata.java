package bfi.pdfextractor.bfipdfextractor.domain.model;

import java.time.Duration;
import java.time.Instant;

/**
 * Domain value object containing metadata about the processing operation.
 * Pure domain concept - no infrastructure concerns.
 */
public final class ProcessingMetadata {
    private final Instant processedAt;
    private final Duration processingTime;
    private final String algorithm;
    private final String documentId;

    public ProcessingMetadata(Instant processedAt,
                             Duration processingTime,
                             String algorithm,
                             String documentId) {
        this.processedAt = processedAt;
        this.processingTime = processingTime;
        this.algorithm = algorithm;
        this.documentId = documentId;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public Duration getProcessingTime() {
        return processingTime;
    }

    public String getAlgorithm() {
        return algorithm;
    }

    public String getDocumentId() {
        return documentId;
    }

    public boolean wasProcessedRecently(Duration threshold) {
        return Duration.between(processedAt, Instant.now()).compareTo(threshold) < 0;
    }

    public boolean wasProcessingFast(Duration threshold) {
        return processingTime.compareTo(threshold) < 0;
    }
}
