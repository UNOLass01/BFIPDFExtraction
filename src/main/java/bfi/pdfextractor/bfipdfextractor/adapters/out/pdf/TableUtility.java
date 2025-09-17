package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;


import bfi.pdfextractor.bfipdfextractor.domain.model.PagedTable;
import bfi.pdfextractor.bfipdfextractor.domain.model.TableRegion;
import bfi.pdfextractor.bfipdfextractor.domain.model.TextBlock;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;

import java.util.*;


public class TableUtility  {
    /**
     * Groups continuous tables that span multiple pages
     */

    public static List<List<PagedTable>> groupContinuousTables(List<PagedTable> allTables) {
        List<List<PagedTable>> groups = new ArrayList<>();
        if (allTables.isEmpty()) return groups;

        List<PagedTable> current = new ArrayList<>();
        current.add(allTables.get(0));
        groups.add(current);

        for (int i = 1; i < allTables.size(); i++) {
            PagedTable prev = allTables.get(i - 1);
            PagedTable cur = allTables.get(i);
            boolean consecutive = cur.getPageNum() == prev.getPageNum() + 1;
            boolean similar = areTablesLikelyContinuous(current.get(0).getTable(), cur.getTable());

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
     * Determines if two tables are likely continuous based on column alignment
     */

    public static boolean areTablesLikelyContinuous(Table t1, Table t2) {
        int c1 = t1.getColCount();
        int c2 = t2.getColCount();
        if (c1 == 0 || c2 == 0 || c1 != c2) return false;
        if (c1 < 4) return false;

        double[] p1 = getColumnPositions(t1);
        double[] p2 = getColumnPositions(t2);
        double start1 = p1[0];
        double start2 = p2[0];
        double sum = 0;
        int len = Math.min(p1.length, p2.length);

        for (int i = 0; i < len; i++) {
            sum += Math.abs((p1[i] - start1) - (p2[i] - start2));
        }
        return (sum / len) < 20.0;
    }

    /**
     * Calculates column positions for table alignment comparison
     */

    public static double[] getColumnPositions(Table table) {
        int colCount = table.getColCount();
        double[] positions = new double[colCount];

        for (int i = 0; i < colCount; i++) {
            double minX = Double.MAX_VALUE;
            for (int j = 0; j < table.getRowCount(); j++) {
                List<RectangularTextContainer> row = table.getRows().get(j);
                if (i < row.size()) {
                    RectangularTextContainer cell = row.get(i);
                    if (cell != null && cell.getText() != null && !cell.getText().trim().isEmpty()) {
                        minX = Math.min(minX, cell.getLeft());
                    }
                }
            }
            positions[i] = (minX == Double.MAX_VALUE) ? 0 : minX;
        }
        return positions;
    }

    /**
     * Checks if a table meets minimum criteria for extraction
     */

    public static boolean isLikelyTable(Table table) {
        return table != null && table.getRowCount() >= 2 && table.getColCount() >= 2;
    }

    /**
     * Detects overlap between text blocks and table regions
     */
    public static boolean blocksOverlap(TextBlock block, TableRegion region) {
        return !(block.getY() + block.getHeight() < region.getTop() ||
                block.getY() > region.getBottom() ||
                block.getX() + block.getWidth() < region.getLeft() ||
                block.getX() > region.getRight());
    }



    /**
     * Wrapper for text blocks with page number information
     */
    private static class PagedTextBlock {
        TextBlock block;
        int pageNum;

        PagedTextBlock(TextBlock block, int pageNum) {
            this.block = block;
            this.pageNum = pageNum;
        }
    }



}
