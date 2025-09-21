package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentExtractor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TextExtractor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.StoragePort;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.domain.service.DocumentProcessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Focused PDF extraction adapter - uses configured beans properly.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class PdfExtractionAdapter implements DocumentExtractor {

    private final DocumentClassifier classifier;
    private final TextExtractor textExtractor;
    private final DocumentContentProcessor documentContentProcessor;
    private final DocumentProcessor documentProcessor;
    private final StoragePort storage;
    private final @Qualifier("outputDirectory") Path tempOutputDir;

    @Override
    public DocumentExtractionResult extractContent(byte[] documentContent, String filename) {
        File tempFile = null;
        Instant startTime = Instant.now();

        try {
            // Create temp file from bytes
            tempFile = createTempFile(documentContent, filename);

            // ✅ Use your existing proven PDF extraction logic
            String resultContent = executePdfExtraction(tempFile);
            String algorithm = determineAlgorithm(tempFile);

            // ✅ Use DocumentProcessor domain service for clean domain result creation
            return documentProcessor.processExtractionResult(
                resultContent, algorithm, filename, startTime);

        } catch (Exception e) {
            log.error("PDF extraction failed for: {}", filename, e);
            throw new RuntimeException("PDF extraction failed", e);
        } finally {
            if (tempFile != null && tempFile.exists()) {
                boolean deleted = tempFile.delete();
                if (!deleted) {
                    log.warn("Failed to delete temporary file: {}", tempFile.getAbsolutePath());
                }
            }
        }
    }

    /**
     * Uses existing DocumentContentProcessor logic with FilesystemStorageAdapter for clean I/O.
     * All PDF processing logic preserved while using proper storage abstraction.
     */
    private String executePdfExtraction(File pdf) throws Exception {
        DocumentClassifier.PDFType type = classifier.classify(pdf);

        if (type == DocumentClassifier.PDFType.NUMERIC) {
            // ✅ Use FilesystemStorageAdapter for clean I/O operations
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path tempRawPath = storage.resolve(tempOutputDir, "temp_raw_" + timestamp + ".csv");
            Path tempFormattedPath = storage.resolve(tempOutputDir, "temp_formatted_" + timestamp + ".csv");

            try {
                // ✅ Use existing DocumentContentProcessor logic - PRESERVED
                documentContentProcessor.extractMixedContentToCsv(pdf, tempRawPath);
                boolean ok = documentContentProcessor.writeStructuredCsvData(tempRawPath, tempFormattedPath);

                Path resultPath = ok ? tempFormattedPath : tempRawPath;
                String content = Files.readString(resultPath);

                // ✅ Clean up using storage abstraction
                storage.deleteIfExists(tempRawPath);
                storage.deleteIfExists(tempFormattedPath);

                return content;
            } catch (Exception e) {
                // Clean up on error using storage abstraction
                storage.deleteIfExists(tempRawPath);
                storage.deleteIfExists(tempFormattedPath);
                throw e;
            }
        } else {
            // ✅ Use existing OCR logic - PRESERVED
            return textExtractor.extractText(pdf, type);
        }
    }

    private String determineAlgorithm(File pdf) throws Exception {
        DocumentClassifier.PDFType type = classifier.classify(pdf);
        return type == DocumentClassifier.PDFType.NUMERIC ? "Tabula+CSV" : "OCR";
    }

    private File createTempFile(byte[] content, String filename) throws IOException {
        File tempFile = new File(System.getProperty("java.io.tmpdir") + "/" + filename);
        Files.write(tempFile.toPath(), content);
        return tempFile;
    }
}
