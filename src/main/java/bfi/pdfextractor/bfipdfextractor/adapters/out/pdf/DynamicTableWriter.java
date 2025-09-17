// File: src/main/java/bfi/pdfextractor/bfipdfextractor/adapters/out/pdf/DynamicTableWriter.java
package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableWriter;
import bfi.pdfextractor.bfipdfextractor.domain.model.Table;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import technology.tabula.RectangularTextContainer;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;



@Component
@Primary
public class DynamicTableWriter implements TableWriter {
    private static final Logger log = LoggerFactory.getLogger(DynamicTableWriter.class);

    // Increase tolerance to better handle column variations
    private static final double ROW_TOLERANCE = 3.0;
    private static final double COLUMN_TOLERANCE = 5.0;
    @Override
    public void writeCSV(List<Table> tables, Path outFile) throws IOException {
        if (outFile.getParent() != null) {
            Files.createDirectories(outFile.getParent());
        }
        try (BufferedWriter w = Files.newBufferedWriter(outFile, StandardCharsets.UTF_8)) {
            for (int ti = 0; ti < tables.size(); ti++) {
                Table t = tables.get(ti);
                // Write header
                List<String> header = t.getHeader() != null ? t.getHeader() : Collections.emptyList();
                writeLine(w, header);
                // Write rows
                if (t.getRows() != null) {
                    for (List<String> row : t.getRows()) {
                        writeLine(w, row != null ? row : Collections.emptyList());
                    }
                }
                if (ti < tables.size() - 1) {
                    w.write("\n"); // blank line between tables
                }
            }
        }
        log.info("Wrote {} tables to CSV: {}", tables.size(), outFile);
    }

    private void writeLine(BufferedWriter w, List<String> cells) throws IOException {
        for (int i = 0; i < cells.size(); i++) {
            String cell = cells.get(i);
            w.write(escapeCsv(cell));
            if (i < cells.size() - 1) w.write(',');
        }
        w.write('\n');
    }

    public static String escapeCsv(String content) {
        if (content == null) return "";
        boolean hasSpecial = content.indexOf(',') >= 0 || content.indexOf('"') >= 0 || content.indexOf('\n') >= 0 || content.indexOf('\r') >= 0;
        if (hasSpecial) {
            return '"' + content.replace("\"", "\"\"") + '"';
        }
        return content;
    }

   @Override
   public void write(Appendable writer, technology.tabula.Table table) throws IOException {
       // Extract all cells with their coordinates
       List<CellInfo> allCells = new ArrayList<>();
       for (List<RectangularTextContainer> row : table.getRows()) {
           for (RectangularTextContainer cell : row) {
               allCells.add(new CellInfo(cell));
           }
       }

       // Cluster cell tops into row lines
       List<Double> rowLines = clusterPositions(allCells, true,     ROW_TOLERANCE);
       // Cluster cell lefts into column lines
       List<Double> colLines = clusterPositions(allCells, false, COLUMN_TOLERANCE);

       int numRows = rowLines.size();
       int numCols = colLines.size();



       // Financial table empty-first-column logic disabled
       boolean hasEmptyFirstColumn = false;

       // Build grid: rows x columns, fill empty with ""
       String[][] grid = new String[numRows][numCols];
       for (String[] row : grid) Arrays.fill(row, "");

       // First pass: place cells that clearly belong to a specific column
       for (CellInfo cell : allCells) {
           int rowIdx = findClosestIndex(rowLines, cell.top);
           int colIdx = findBestColumnIndex(cell, colLines, hasEmptyFirstColumn);

           // Ensure we don't overwrite non-empty cells (for handling complex overlaps)
           if (grid[rowIdx][colIdx].isEmpty() ||
                   (cell.text.length() > grid[rowIdx][colIdx].length() && !cell.text.trim().isEmpty())) {
               grid[rowIdx][colIdx] = escapeCsv(cell.text);
           }
       }

       // (empty-first-column enforcement disabled)

       // Write grid to CSV
       for (String[] row : grid) {
           for (int i = 0; i < row.length; i++) {
               writer.append(row[i]);
               if (i < row.length - 1) writer.append(",");
           }
           writer.append("\n");
       }
   }
    private int findBestColumnIndex(CellInfo cell, List<Double> colLines, boolean hasEmptyFirstColumn) {
        // If there are no column lines, return 0
        if (colLines.isEmpty()) return 0;

        // Find the closest column by finding the minimum absolute distance to any column line
        double minDist = Double.MAX_VALUE;
        int closestIdx = 0;
        for (int i = 0; i < colLines.size(); i++) {
            double dist = Math.abs(cell.left - colLines.get(i));
            if (dist < minDist) {
                minDist = dist;
                closestIdx = i;
            }
        }

        // For financial tables with empty first column, handle special case
        if (hasEmptyFirstColumn) {
            // Always ensure first column is empty in financial statements
            if (closestIdx == 0 && !cell.text.trim().isEmpty()) {
                // Find next non-empty column to place the cell
                if (colLines.size() > 1) {
                    // Try the second column first
                    double distToSecondCol = Math.abs(cell.left - colLines.get(1));
                    if (distToSecondCol < COLUMN_TOLERANCE * 3.0) {
                        return 1; // Assign to second column
                    }

                    // Otherwise find best column after the first
                    int bestCol = 1;
                    minDist = distToSecondCol;
                    for (int i = 2; i < colLines.size(); i++) {
                        double dist = Math.abs(cell.left - colLines.get(i));
                        if (dist < minDist) {
                            minDist = dist;
                            bestCol = i;
                        }
                    }
                    return bestCol;
                } else {
                    return 1; // Need at least one column for content
                }
            }
        }

        return closestIdx;
    }

    // Helper: cluster positions (top or left) with tolerance
    private List<Double> clusterPositions(List<CellInfo> cells, boolean isRow, double tolerance) {
        // Extract positions
        List<Double> allPositions = new ArrayList<>();
        for (CellInfo cell : cells) {
            double pos = isRow ? cell.top : cell.left;
            allPositions.add(pos);
        }

        // Sort positions
        Collections.sort(allPositions);

        // Cluster positions that are close to each other
        List<Double> clusteredPositions = new ArrayList<>();
        if (!allPositions.isEmpty()) {
            double currentCluster = allPositions.get(0);
            clusteredPositions.add(currentCluster);

            for (double pos : allPositions) {
                if (Math.abs(pos - currentCluster) > tolerance) {
                    currentCluster = pos;
                    clusteredPositions.add(currentCluster);
                }
            }
        }

        return clusteredPositions;
    }

    // Helper class to hold cell text and bounding box
    private static class CellInfo {
        String text;
        double left, top, width, height;
        CellInfo(RectangularTextContainer cell) {
            this.text = cell.getText().replace("\r", "").replace("\n", " ").trim();
            this.left = cell.getLeft();
            this.top = cell.getTop();
            this.width = cell.getWidth();
            this.height = cell.getHeight();
        }
    }


    // Helper: find closest index in sorted list
    private int findClosestIndex(List<Double> positions, double value) {
        double minDist = Double.MAX_VALUE;
        int idx = 0;
        for (int i = 0; i < positions.size(); i++) {
            double dist = Math.abs(positions.get(i) - value);
            if (dist < minDist) {
                minDist = dist;
                idx = i;
            }
        }
        return idx;
    }
}