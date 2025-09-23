package bfi.pdfextractor.bfipdfextractor.application.services;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
public class PdfExtractionServiceDocumentIdTest {

    @Autowired
    private PdfExtractionService pdfExtractionService;

    @Test
    public void testUniqueDocumentIdGeneration() throws Exception {
        // Use reflection to access the private method for testing
        Method generateMethod = PdfExtractionService.class.getDeclaredMethod("generateUniqueDocumentId", String.class);
        generateMethod.setAccessible(true);

        // Test with different filenames
        String docId1 = (String) generateMethod.invoke(pdfExtractionService, "invoice.pdf");

        // Add small delay to ensure different timestamp
        Thread.sleep(1100); // Wait just over 1 second

        String docId2 = (String) generateMethod.invoke(pdfExtractionService, "report.pdf");
        String docId3 = (String) generateMethod.invoke(pdfExtractionService, "invoice.pdf");

        // Verify format: filename_YYYYMMDD_HHMMSS
        assertTrue(docId1.matches("invoice_\\d{8}_\\d{6}"), "Document ID should match pattern: " + docId1);
        assertTrue(docId2.matches("report_\\d{8}_\\d{6}"), "Document ID should match pattern: " + docId2);
        assertTrue(docId3.matches("invoice_\\d{8}_\\d{6}"), "Document ID should match pattern: " + docId3);

        // Verify uniqueness (different timestamps due to delay)
        assertNotEquals(docId1, docId3, "Document IDs should be unique due to timestamp difference");

        // Verify filename extraction
        assertTrue(docId1.startsWith("invoice_"), "Document ID should start with filename");
        assertTrue(docId2.startsWith("report_"), "Document ID should start with filename");

        System.out.println("Generated Document IDs:");
        System.out.println("1. " + docId1);
        System.out.println("2. " + docId2);
        System.out.println("3. " + docId3);
    }

    @Test
    public void testDocumentIdSanitization() throws Exception {
        Method generateMethod = PdfExtractionService.class.getDeclaredMethod("generateUniqueDocumentId", String.class);
        generateMethod.setAccessible(true);

        // Test with special characters that should be sanitized
        String docId = (String) generateMethod.invoke(pdfExtractionService, "my file@#$.pdf");

        // Should replace special characters with underscores
        assertTrue(docId.startsWith("my_file___"), "Special characters should be sanitized: " + docId);
        assertTrue(docId.matches("my_file____\\d{8}_\\d{6}"), "Sanitized ID should match pattern: " + docId);

        System.out.println("Sanitized Document ID: " + docId);
    }
}
