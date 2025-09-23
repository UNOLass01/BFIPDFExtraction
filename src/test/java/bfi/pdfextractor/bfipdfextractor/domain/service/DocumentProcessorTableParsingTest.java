package bfi.pdfextractor.bfipdfextractor.domain.service;

import bfi.pdfextractor.bfipdfextractor.domain.model.ContentBlock;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class DocumentProcessorTableParsingTest {

    @Test
    void parsesTableBetweenMarkers_intoTableDataRows() {
        // Arrange: raw content with page and table markers
        String raw = String.join("\n",
                "### PAGE 1 ###",
                "Some intro text",
                "--- TABLE BEGIN ---",
                "Name,Age,City",
                "John,25,Paris",
                "Alice,30,London",
                "--- TABLE END ---",
                "Trailing text"
        );

        ContentClassifier classifier = new ContentClassifier();
        DocumentProcessor processor = new DocumentProcessor(classifier);

        // Act: process extraction result as if from Tabula
        DocumentExtractionResult result = processor.processExtractionResult(raw, "Tabula+CSV", "file.pdf", Instant.now());

        // Assert: classified as NUMERIC and table data extracted
        assertEquals(DocumentType.NUMERIC, result.getType());
        List<ContentBlock> blocks = result.getContent();
        assertFalse(blocks.isEmpty());

        ContentBlock.TableContent tableBlock = null;
        for (ContentBlock b : blocks) {
            if (b instanceof ContentBlock.TableContent) {
                tableBlock = (ContentBlock.TableContent) b;
                break;
            }
        }
        assertNotNull(tableBlock, "Expected a table block parsed between markers");

        List<List<String>> rows = tableBlock.getTableDataRows();
        assertEquals(3, rows.size());
        assertEquals(List.of("Name", "Age", "City"), rows.get(0));
        assertEquals(List.of("John", "25", "Paris"), rows.get(1));
        assertEquals(List.of("Alice", "30", "London"), rows.get(2));
    }
}

