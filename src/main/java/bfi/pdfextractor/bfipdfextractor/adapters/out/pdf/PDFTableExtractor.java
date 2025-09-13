// File: src/main/java/bfi/pdfextractor/bfipdfextractor/adapters/out/pdf/PDFTableExtractor.java
package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableExtractor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableProcessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;
import org.apache.log4j.Logger;  // For consistency with original
import org.springframework.stereotype.Component;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Component
public class PDFTableExtractor implements TableExtractor {
    private static final Logger logger = Logger.getLogger(PDFTableExtractor.class);
    private static final double POSITION_SIMILARITY_THRESHOLD = 20.0;
    private final TableProcessor sanitizer;  // Injected for post-processing

    @Override
    public List<bfi.pdfextractor.bfipdfextractor.domain.model.Table> extractTables(File pdf, DocumentClassifier.PDFType type) throws Exception {
        if (type != DocumentClassifier.PDFType.NUMERIC) {
            logger.warn("Table extraction skipped for SCANNED PDF");
            return Collections.emptyList();
        }
        List<bfi.pdfextractor.bfipdfextractor.domain.model.Table> allTables = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            ObjectExtractor oe = new ObjectExtractor(document);
            SpreadsheetExtractionAlgorithm algo = new SpreadsheetExtractionAlgorithm();

            List<PagedTable> pagedTables = new ArrayList<>();
            for (int pageNum = 1; pageNum <= document.getNumberOfPages(); pageNum++) {
                Page page = oe.extract(pageNum);
                for (Table t : algo.extract(page)) {
                    pagedTables.add(new PagedTable(t, pageNum));
                }
            }
            List<List<PagedTable>> tableGroups = groupContinuousTables(pagedTables);

            // Convert groups directly to domain tables
            for (List<PagedTable> group : tableGroups) {
                if (!group.isEmpty()) {
                    allTables.add(convertGroupToDomainTable(pdf.getName(), group));
                }
            }
            oe.close();
        } catch (Exception e) {
            logger.error("Failed to extract tables", e);
            throw e;
        }
        // Post-process with sanitizer
        return sanitizer.sanitizeAll(allTables);
    }

    private bfi.pdfextractor.bfipdfextractor.domain.model.Table convertGroupToDomainTable(String sourceName, List<PagedTable> group) {
        // Header from first table's first row
        Table first = group.get(0).table;
        List<String> header = new ArrayList<>();
        if (!first.getRows().isEmpty()) {
            for (RectangularTextContainer cell : first.getRows().get(0)) {
                header.add(cell != null ? String.valueOf(cell.getText()) : "");
            }
        }
        // Rows from all tables, skipping header row for each
        List<List<String>> rows = new ArrayList<>();
        for (PagedTable pt : group) {
            Table t = pt.table;
            for (int i = 1; i < t.getRowCount(); i++) {
                List<String> strRow = new ArrayList<>();
                for (RectangularTextContainer cell : t.getRows().get(i)) {
                    strRow.add(cell != null ? String.valueOf(cell.getText()) : "");
                }
                rows.add(strRow);
            }
        }
        return new bfi.pdfextractor.bfipdfextractor.domain.model.Table(sourceName, group.get(0).pageNum, header, rows);
    }

    // Adapted from original: groupContinuousTables
    private List<List<PagedTable>> groupContinuousTables(List<PagedTable> allTables) {
        List<List<PagedTable>> groups = new ArrayList<>();
        if (allTables.isEmpty()) return groups;
        List<PagedTable> current = new ArrayList<>();
        current.add(allTables.get(0));
        groups.add(current);
        for (int i = 1; i < allTables.size(); i++) {
            PagedTable prev = allTables.get(i - 1);
            PagedTable cur = allTables.get(i);
            boolean consecutive = cur.pageNum == prev.pageNum + 1;
            boolean continuous = areTablesLikelyContinuous(current.get(0).table, cur.table);
            if (consecutive && continuous) {
                current.add(cur);
            } else {
                current = new ArrayList<>();
                current.add(cur);
                groups.add(current);
            }
        }
        return groups;
    }

    private boolean areTablesLikelyContinuous(Table t1, Table t2) {
        int c1 = t1.getColCount(), c2 = t2.getColCount();
        if (c1 != c2 || c1 < 4) return false;
        double[] p1 = getColumnPositions(t1);
        double[] p2 = getColumnPositions(t2);
        double s1 = p1[0], s2 = p2[0];
        double sum = 0;
        int len = Math.min(p1.length, p2.length);
        for (int i = 0; i < len; i++) sum += Math.abs((p1[i] - s1) - (p2[i] - s2));
        double avg = sum / len;
        return avg < POSITION_SIMILARITY_THRESHOLD;
    }

    private double[] getColumnPositions(Table table) {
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


    // Inner class from original
    private static class PagedTable {
        Table table;
        int pageNum;
        PagedTable(Table table, int pageNum) {
            this.table = table;
            this.pageNum = pageNum;
        }
    }
}