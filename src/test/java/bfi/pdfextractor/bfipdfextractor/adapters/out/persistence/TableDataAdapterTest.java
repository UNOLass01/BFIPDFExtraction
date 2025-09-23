package bfi.pdfextractor.bfipdfextractor.adapters.out.persistence;

import bfi.pdfextractor.bfipdfextractor.domain.model.TableRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
public class TableDataAdapterTest {

    @Autowired
    private TableDataAdapter tableDataAdapter;

    @Test
    public void testSaveAndRetrieveTableData() {
        // Given: Sample CSV table data
        List<List<String>> csvTableData = Arrays.asList(
            Arrays.asList("Name", "Age", "City"),
            Arrays.asList("John", "25", "Paris"),
            Arrays.asList("Alice", "30", "London"),
            Arrays.asList("Bob", "35", "Madrid")
        );

        String documentId = "test_doc_123";
        int pageNumber = 1;
        int tableIndex = 1;

        // When: Save table data to database
        tableDataAdapter.saveTableData(documentId, pageNumber, tableIndex, csvTableData);

        // Then: Retrieve and verify data
        List<TableRecord> retrievedTables = tableDataAdapter.getTablesByDocument(documentId);

        assertNotNull(retrievedTables);
        assertEquals(1, retrievedTables.size());

        TableRecord record = retrievedTables.get(0);
        assertEquals(documentId, record.getDocumentId());
        assertEquals(pageNumber, record.getPageNumber());
        assertEquals(tableIndex, record.getTableIndex());
        assertEquals(4, record.getRowCount()); // 4 rows including header
        assertEquals(3, record.getColumnCount()); // 3 columns

        // Verify table data content
        List<List<String>> savedData = record.getTableData();
        assertEquals(4, savedData.size());
        assertEquals(Arrays.asList("Name", "Age", "City"), savedData.get(0));
        assertEquals(Arrays.asList("John", "25", "Paris"), savedData.get(1));
        assertEquals(Arrays.asList("Alice", "30", "London"), savedData.get(2));
        assertEquals(Arrays.asList("Bob", "35", "Madrid"), savedData.get(3));
    }

    @Test
    public void testMultipleTablesPerDocument() {
        // Given: Multiple tables for same document
        List<List<String>> table1 = Arrays.asList(
            Arrays.asList("Product", "Price"),
            Arrays.asList("Book", "10.99")
        );

        List<List<String>> table2 = Arrays.asList(
            Arrays.asList("Category", "Count"),
            Arrays.asList("Fiction", "50"),
            Arrays.asList("Non-Fiction", "25")
        );

        String documentId = "multi_table_doc";

        // When: Save multiple tables
        tableDataAdapter.saveTableData(documentId, 1, 1, table1);
        tableDataAdapter.saveTableData(documentId, 2, 1, table2);

        // Then: Verify both tables are saved
        List<TableRecord> tables = tableDataAdapter.getTablesByDocument(documentId);
        assertEquals(2, tables.size());

        // Verify tables are ordered by page then table index
        assertEquals(1, tables.get(0).getPageNumber());
        assertEquals(2, tables.get(1).getPageNumber());
    }

    @Test
    public void testDeleteTablesByDocument() {
        // Given: Tables saved for a document
        List<List<String>> tableData = Arrays.asList(
            Arrays.asList("Header1", "Header2"),
            Arrays.asList("Value1", "Value2")
        );

        String documentId = "delete_test_doc";
        tableDataAdapter.saveTableData(documentId, 1, 1, tableData);

        // Verify table exists
        assertEquals(1, tableDataAdapter.getTablesByDocument(documentId).size());

        // When: Delete tables
        tableDataAdapter.deleteTablesByDocument(documentId);

        // Then: Tables should be deleted
        assertTrue(tableDataAdapter.getTablesByDocument(documentId).isEmpty());
    }
}
