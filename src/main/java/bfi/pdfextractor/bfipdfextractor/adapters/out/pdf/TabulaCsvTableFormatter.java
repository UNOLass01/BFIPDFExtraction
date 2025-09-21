// File: src/main/java/bfi/pdfextractor/bfipdfextractor/adapters/out/pdf/DynamicTableWriter.java
package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableWriter;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableCellDto;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;



@Component
@Primary
public class TabulaCsvTableFormatter implements TableWriter {
    private static final Logger log = LoggerFactory.getLogger(TabulaCsvTableFormatter.class);

    private static final double ROW_TOLERANCE = 3.0;
    private static final double COLUMN_TOLERANCE = 5.0;




   @Override
   public void writeCSV(Appendable writer, TableDto table) throws IOException {
       // Extract all cells with their coordinates
       List<CellInfo> allCells = new ArrayList<>();
       for (List<TableCellDto> row : table.getRows()) {
           for (TableCellDto cell : row) {
               allCells.add(new CellInfo(cell));
           }
       }

       // Cluster cell tops into row lines
       List<Double> rowLines = clusterSpatialPositions(allCells, true,     ROW_TOLERANCE);
       // Cluster cell lefts into column lines
       List<Double> colLines = clusterSpatialPositions(allCells, false, COLUMN_TOLERANCE);

       int numRows = rowLines.size();
       int numCols = colLines.size();

       boolean hasEmptyFirstColumn = false;

       // Build grid: rows x columns, fill empty with ""
       String[][] grid = new String[numRows][numCols];
       for (String[] row : grid) Arrays.fill(row, "");

       // First pass: place cells that clearly belong to a specific column
       for (CellInfo cell : allCells) {
           int rowIdx = findNearestPositionIndex(rowLines, cell.getTopPosition());
           int colIdx = determineOptimalColumnIndex(cell, colLines, hasEmptyFirstColumn);

           // Ensure we don't overwrite non-empty cells (for handling complex overlaps)
           if (grid[rowIdx][colIdx].isEmpty() ||
                   (cell.getContent().length() > grid[rowIdx][colIdx].length() && !cell.getContent().trim().isEmpty())) {
               grid[rowIdx][colIdx] = escapeCsvContent(cell.getContent());
           }
       }
       if (numCols > 1) {
           boolean firstColEmpty = true;
           for (int r = 0; r < numRows; r++) {
               if (grid[r][0] != null && !grid[r][0].trim().isEmpty()) {
                   firstColEmpty = false;
                   break;
               }
           }
           if (firstColEmpty) {
               String[][] newGrid = new String[numRows][numCols - 1];
               for (int r = 0; r < numRows; r++) {
                   System.arraycopy(grid[r], 1, newGrid[r], 0, numCols - 1);
               }
               grid = newGrid;
               numCols = numCols - 1;
           }
       }
       for (String[] row : grid) {
           for (int i = 0; i < row.length; i++) {
               writer.append(row[i]);
               if (i < row.length - 1) writer.append(",");
           }
           writer.append("\n");
       }
   }

    public static String escapeCsvContent(String content) {
        if (content == null) return "";
        boolean hasSpecial = content.indexOf(',') >= 0 || content.indexOf('"') >= 0 || content.indexOf('\n') >= 0 || content.indexOf('\r') >= 0;
        if (hasSpecial) {
            return '"' + content.replace("\"", "\"\"") + '"';
        }
        return content;
    }

    /**
     * Determines the optimal column index for cell placement based on spatial positioning
     * @param cell Info information about the cell including position and content
     * @param hasEmptyFirstColumn Boundaries list of column boundary positions
     * @param colLines Empty First Column whether to maintain empty first column for financial tables
     * @return optimal column index for cell placement
     **/
    private int determineOptimalColumnIndex(CellInfo cell, List<Double> colLines, boolean hasEmptyFirstColumn) {
        // If there are no column lines, return 0
        if (colLines.isEmpty()) return 0;

        // Find the closest column by finding the minimum absolute distance to any column line
        double minDist = Double.MAX_VALUE;
        int closestIdx = 0;
        for (int i = 0; i < colLines.size(); i++) {
            double dist = Math.abs(cell.getLeftPosition() - colLines.get(i));
            if (dist < minDist) {
                minDist = dist;
                closestIdx = i;
            }
        }

        // For financial tables with empty first column, handle special case
        if (hasEmptyFirstColumn) {
            // Always ensure first column is empty in financial statements
            if (closestIdx == 0 && !cell.getContent().trim().isEmpty()) {
                // Find next non-empty column to place the cell
                if (colLines.size() > 1) {
                    // Try the second column first
                    double distToSecondCol = Math.abs(cell.getLeftPosition() - colLines.get(1));
                    if (distToSecondCol < COLUMN_TOLERANCE * 3.0) {
                        return 1; // Assign to second column
                    }

                    // Otherwise find best column after the first
                    int bestCol = 1;
                    minDist = distToSecondCol;
                    for (int i = 2; i < colLines.size(); i++) {
                        double dist = Math.abs(cell.getLeftPosition() - colLines.get(i));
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

    /**
     * Groups cell positions into clusters based on spatial proximity
     * @param cells list of all cell information
     * @param isRow true for row clustering, false for column clustering
     * @param tolerance maximum distance for grouping positions
     * @return list of clustered position values
     */
    private List<Double> clusterSpatialPositions(List<CellInfo> cells, boolean isRow, double tolerance) {
        // Extract positions
        List<Double> allPositions = new ArrayList<>();
        for (CellInfo cell : cells) {
            double pos = isRow ? cell.getTopPosition() : cell.getLeftPosition();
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


    /**
     * Finds the index of the closest position in a sorted list of values
     * @param positions sorted list of position values
     * @param value to find closest match for
     * @return index of closest position
     */
    private int findNearestPositionIndex(List<Double> positions, double value) {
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
    /**
     * Container for table cell information including content and spatial coordinates
     */
    private static class CellInfo {
        private final String content;
        private final double leftPosition;
        private final double topPosition;
        private final double cellWidth;
        private final double cellHeight;

        CellInfo(TableCellDto cell) {
            this.content = cell.getContent();
            this.leftPosition = cell.getLeft();
            this.topPosition = cell.getTop();
            this.cellWidth = cell.getWidth();
            this.cellHeight = cell.getHeight();
        }

        // Getters
        public String getContent() { return content; }
        public double getLeftPosition() { return leftPosition; }
        public double getTopPosition() { return topPosition; }
        public double getCellWidth() { return cellWidth; }
        public double getCellHeight() { return cellHeight; }
    }
}