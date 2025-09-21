package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;


import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableProcessor;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.PagedTable;
import bfi.pdfextractor.bfipdfextractor.domain.model.TableRegion;
import bfi.pdfextractor.bfipdfextractor.domain.model.TextBlock;
import bfi.pdfextractor.bfipdfextractor.domain.service.TableValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Table processor adapter - now delegates validation to domain service.
 * Focuses only on infrastructure concerns while preserving all processing logic.
 */
@Component
@RequiredArgsConstructor
public class DocumentTableProcessor implements TableProcessor {

    private final TableValidator tableValidator; // ✅ Domain service injection

    /**
     * Groups tables that span across multiple pages based on structural similarity.
     * Tables are grouped when they appear on consecutive pages and have similar column structure.
     *
     * @param allTables list of all extracted tables with page information
     * @return list of grouped table sequences, each group representing a continuous table
     */
    @Override
    public  List<List<PagedTable>> groupMultiPageTableSequences(List<PagedTable> allTables) {
        List<List<PagedTable>> groups = new ArrayList<>();
        if (allTables.isEmpty()) return groups;

        List<PagedTable> current = new ArrayList<>();
        current.add(allTables.get(0));
        groups.add(current);

        for (int i = 1; i < allTables.size(); i++) {
            PagedTable prev = allTables.get(i - 1);
            PagedTable cur = allTables.get(i);
            boolean consecutive = cur.getPageNum() == prev.getPageNum() + 1;
            // ✅ Use domain service for structural validation
            boolean similar = tableValidator.areTablesStructurallyCompatible(
                current.get(0).getTable(), cur.getTable());

            if (consecutive && similar) {
                current.add(cur);
            } else {
                current = new ArrayList<>();
                current.add(cur);
                groups.add(current);
            }
        }
        return groups;
    }

    /**
     * ✅ Delegate to domain service for table validation
     */
    @Override
    public boolean isValidTableStructure(TableDto table) {
        return tableValidator.isValidTableStructure(table);
    }

    /**
     * Detects overlap between text blocks and table regions
     */
    @Override
    public boolean detectSpatialOverlap(TextBlock block, TableRegion region) {
        return !(block.getY() + block.getHeight() < region.getTop() ||
                block.getY() > region.getBottom() ||
                block.getX() + block.getWidth() < region.getLeft() ||
                block.getX() > region.getRight());
    }

    // ✅ Keep utility methods for infrastructure processing
    public static List<List<String>> removeEmptyRowsAndColumns(List<List<String>> grid) {
        if (grid.isEmpty()) return grid;
        int rows = grid.size();
        int cols = grid.get(0).size();
        boolean[] emptyRow = new boolean[rows];
        boolean[] emptyCol = new boolean[cols];
        // Mark empty
        for (int r = 0; r < rows; r++) {
            emptyRow[r] = grid.get(r).stream().allMatch(s -> s.trim().isEmpty());
        }
        for (int c = 0; c < cols; c++) {
            emptyCol[c] = true;
            for (int r = 0; r < rows; r++) {
                if (!grid.get(r).get(c).trim().isEmpty()) {
                    emptyCol[c] = false;
                    break;
                }
            }
        }
        // Preserve first column if empty (as per original)
        if (emptyCol.length > 0) emptyCol[0] = false;
        // Build cleaned
        List<List<String>> cleaned = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            if (!emptyRow[r]) {
                List<String> newRow = new ArrayList<>();
                for (int c = 0; c < cols; c++) {
                    if (!emptyCol[c]) newRow.add(grid.get(r).get(c));
                }
                cleaned.add(newRow);
            }
        }
        return cleaned;
    }

    public static String escapeCsvCellContent(String cell) {
        if (cell == null) return "";
        if (cell.contains(",") || cell.contains("\"") || cell.contains("\n")) {
            return "\"" + cell.replace("\"", "\"\"") + "\"";
        }
        return cell;
    }
}
