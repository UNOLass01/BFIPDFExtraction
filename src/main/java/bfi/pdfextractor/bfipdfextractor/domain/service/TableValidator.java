package bfi.pdfextractor.bfipdfextractor.domain.service;

import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableCellDto;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Domain service for table validation business logic.
 * Contains the strengthened validation logic that fixes your PDF extraction issues.
 */
@Service
public class TableValidator {

    /**
     * Main validation method - strengthened to prevent text from being classified as tables.
     * This is actively used by DocumentTableProcessor and provides real value.
     */
    public boolean isValidTableStructure(TableDto table) {
        if (table.getRows().isEmpty()) return false;

        // Must have at least 2 rows (typically header + data rows)
        if (table.getRows().size() < 2) return false;

        // Must have at least 2 columns to be considered tabular data
        int expectedCols = table.getRows().get(0).size();
        if (expectedCols < 2) return false;

        // Check for consistent column count across all rows
        for (List<TableCellDto> row : table.getRows()) {
            if (row.size() != expectedCols) return false;
        }

        // Count non-empty cells and analyze content distribution
        int nonEmptyCells = 0;
        int totalCells = 0;
        int rowsWithMultipleNonEmptyCells = 0;

        for (List<TableCellDto> row : table.getRows()) {
            int nonEmptyInRow = 0;
            for (TableCellDto cell : row) {
                totalCells++;
                if (cell.getContent() != null && !cell.getContent().trim().isEmpty()) {
                    nonEmptyCells++;
                    nonEmptyInRow++;
                }
            }
            if (nonEmptyInRow >= 2) {
                rowsWithMultipleNonEmptyCells++;
            }
        }

        // Require minimum cell density (at least 25% of cells have content)
        double fillRatio = (double) nonEmptyCells / totalCells;
        if (fillRatio < 0.25) return false;

        // Require minimum absolute number of non-empty cells
        if (nonEmptyCells < 4) return false;

        // Require at least 2 rows with multiple non-empty cells (indicates tabular structure)
        if (rowsWithMultipleNonEmptyCells < 2) return false;

        // Additional check: look for numeric/structured content patterns
        int numericCells = 0;
        for (List<TableCellDto> row : table.getRows()) {
            for (TableCellDto cell : row) {
                String content = cell.getContent();
                if (content != null && content.trim().matches(".*\\d.*")) {
                    numericCells++;
                }
            }
        }

        // Tables should have some numeric content or very regular structure
        double numericRatio = (double) numericCells / nonEmptyCells;
        return !(numericRatio < 0.1 && expectedCols < 3);
    }

    /**
     * Validates structural continuity between tables - used by DocumentTableProcessor.
     */
    public boolean areTablesStructurallyCompatible(TableDto table1, TableDto table2) {
        if (table1.getRows().isEmpty() || table2.getRows().isEmpty()) return false;

        int cols1 = table1.getRows().get(0).size();
        int cols2 = table2.getRows().get(0).size();

        return Math.abs(cols1 - cols2) <= 1; // Allow slight variation in column count
    }
}
