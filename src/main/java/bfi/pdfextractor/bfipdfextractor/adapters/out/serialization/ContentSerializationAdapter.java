package bfi.pdfextractor.bfipdfextractor.adapters.out.serialization;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.ContentSerializer;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.domain.model.ContentBlock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Content serializer that works with clean domain model.
 * Converts domain objects to infrastructure output formats.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class ContentSerializationAdapter implements ContentSerializer {

    // Markers used by DocumentProcessor to delineate pages and tables
    private static final String TABLE_BEGIN_MARKER = "--- TABLE BEGIN ---";
    private static final String TABLE_END_MARKER = "--- TABLE END ---";
    private static final String PAGE_MARKER_PREFIX = "### PAGE";

    @Override
    public byte[] serializeToCsv(DocumentExtractionResult result) {
        // For NUMERIC PDFs, extract content from domain objects
        if (result.hasTabularContent()) {
            return extractContentAsBytes(result, true);
        }
        return new byte[0];
    }

    @Override
    public byte[] serializeToText(DocumentExtractionResult result) {
        // For SCANNED PDFs, extract content from domain objects
        if (result.hasTextContent()) {
            return extractContentAsBytes(result, false);
        }
        return new byte[0];
    }

    @Override
    public String getFilename(DocumentExtractionResult result, String originalFilename) {
        // Generate timestamp in the same format: YYYYMMDD_HHMMSS
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
        String timestamp = now.format(formatter);

        // Extract base name from original filename
        String baseName = "content";
        if (originalFilename != null && !originalFilename.isEmpty()) {
            baseName = originalFilename.replaceFirst("\\.[^.]+$", "");
            baseName = baseName.replaceAll("[^a-zA-Z0-9_-]", "_");
        }

        if (result.hasTabularContent()) {
            return baseName + "_" + timestamp + ".csv";
        } else {
            return "ocr_text_" + timestamp + ".txt";
        }
    }

    @Override
    public String getMediaType(DocumentExtractionResult result) {
        if (result.hasTabularContent()) {
            return "text/csv";
        } else {
            return "text/plain";
        }
    }

    private byte[] extractContentAsBytes(DocumentExtractionResult result, boolean includeMarkers) {
        StringBuilder content = new StringBuilder();

        int lastPage = -1;
        for (ContentBlock block : result.getContent()) {
            if (includeMarkers) {
                // Emit page marker when the page changes (preserve original segmentation)
                if (block.getPageNumber() != lastPage) {
                    if (content.length() > 0 && content.charAt(content.length() - 1) != '\n') {
                        content.append('\n');
                    }
                    content.append(PAGE_MARKER_PREFIX).append(' ').append(block.getPageNumber()).append('\n');
                    lastPage = block.getPageNumber();
                }
            }

            if (block.getType() == ContentBlock.ContentType.TABLE) {
                if (includeMarkers) {
                    // Wrap table content with markers to preserve boundaries
                    content.append(TABLE_BEGIN_MARKER).append('\n');
                }

                String tableContent = block.getContent();
                if (tableContent != null && !tableContent.isEmpty()) {
                    content.append(tableContent);
                    if (tableContent.charAt(tableContent.length() - 1) != '\n') {
                        content.append('\n');
                    }
                }

                if (includeMarkers) {
                    content.append(TABLE_END_MARKER).append('\n');
                }
            } else {
                // Text content as-is
                String textContent = block.getContent();
                if (textContent != null && !textContent.isEmpty()) {
                    content.append(textContent);
                    if (textContent.charAt(textContent.length() - 1) != '\n') {
                        content.append('\n');
                    }
                }
            }
        }

        return content.toString().getBytes(StandardCharsets.UTF_8);
    }
}
