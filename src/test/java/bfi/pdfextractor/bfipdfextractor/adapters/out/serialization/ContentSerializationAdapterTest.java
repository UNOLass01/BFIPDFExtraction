package bfi.pdfextractor.bfipdfextractor.adapters.out.serialization;

import bfi.pdfextractor.bfipdfextractor.domain.model.ContentBlock;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentType;
import bfi.pdfextractor.bfipdfextractor.domain.model.ProcessingMetadata;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class ContentSerializationAdapterTest {

    @Test
    void serializeToCsv_includesTableAndPageMarkers() {
        // Arrange
        ContentSerializationAdapter adapter = new ContentSerializationAdapter();

        List<List<String>> tableData = Arrays.asList(
                Arrays.asList("A", "B"),
                Arrays.asList("1", "2")
        );
        ContentBlock text1 = new ContentBlock.TextContent("Intro text line", 1);
        ContentBlock table = new ContentBlock.TableContent("A,B\n1,2\n", 1, 2, 2, tableData);
        ContentBlock text2 = new ContentBlock.TextContent("Footer text", 2);
        List<ContentBlock> blocks = Arrays.asList(text1, table, text2);

        DocumentExtractionResult result = new DocumentExtractionResult(
                DocumentType.NUMERIC,
                blocks,
                2,
                new ProcessingMetadata(Instant.now(), Duration.ofMillis(10), "Tabula+CSV", "doc-1")
        );

        // Act
        byte[] bytes = adapter.serializeToCsv(result);
        String csv = new String(bytes);

        // Assert
        assertTrue(csv.contains("### PAGE 1"), "Should include page 1 marker");
        assertTrue(csv.contains("--- TABLE BEGIN ---"), "Should include table begin marker");
        assertTrue(csv.contains("--- TABLE END ---"), "Should include table end marker");
        assertTrue(csv.contains("A,B\n1,2\n"), "Should include table content lines");
        assertTrue(csv.contains("### PAGE 2"), "Should include page 2 marker before second page content");
        assertTrue(csv.contains("Intro text line"), "Should include text content as-is");
        assertTrue(csv.contains("Footer text"), "Should include trailing text content");
    }

    @Test
    void serializeToText_excludesMarkers() {
        // Arrange
        ContentSerializationAdapter adapter = new ContentSerializationAdapter();

        ContentBlock text = new ContentBlock.TextContent("Some OCR text", 1);
        DocumentExtractionResult result = new DocumentExtractionResult(
                DocumentType.SCANNED,
                Collections.singletonList(text),
                1,
                new ProcessingMetadata(Instant.now(), Duration.ofMillis(10), "OCR", "doc-2")
        );

        // Act
        byte[] bytes = adapter.serializeToText(result);
        String txt = new String(bytes);

        // Assert
        assertEquals("Some OCR text\n", txt);
        assertFalse(txt.contains("### PAGE"));
        assertFalse(txt.contains("--- TABLE BEGIN ---"));
        assertFalse(txt.contains("--- TABLE END ---"));
    }
}

