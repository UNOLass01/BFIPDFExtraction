package bfi.pdfextractor.bfipdfextractor.application.services;

import bfi.pdfextractor.bfipdfextractor.adapters.out.pdf.TableSanitizer;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TextExtractor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableExtractor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableProcessor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableWriter;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.ImageConverter;
import org.apache.pdfbox.Loader;
import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.Table;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.log4j.Logger;  // Or SLF4J if preferred
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PDFProcessingPipeline {
    private static final Logger logger = Logger.getLogger(PDFProcessingPipeline.class);

    private final DocumentClassifier classifier;
    private final TextExtractor textExtractor;
    private final TableExtractor tableExtractor;
    private final TableProcessor tableProcessor;
    private final TableWriter writer;
    private final ImageConverter imageConverter;

    public PDFProcessingPipeline(DocumentClassifier classifier, TextExtractor textExtractor,
                                 TableExtractor tableExtractor, TableProcessor tableProcessor,
                                 TableWriter writer, ImageConverter imageConverter) {
        this.classifier = classifier;
        this.textExtractor = textExtractor;
        this.tableExtractor = tableExtractor;
        this.tableProcessor = tableProcessor;
        this.writer = writer;
        this.imageConverter = imageConverter;
    }

    public Path execute(File pdf, Path outDir) throws Exception {
        DocumentClassifier.PDFType type = classifier.classify(pdf);
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path formattedPath = outDir.resolve("content_" + timestamp + ".csv");

        if (type == DocumentClassifier.PDFType.NUMERIC) {
            extractMixedContent(pdf, formattedPath.toString());
            logger.info("Generated mixed CSV: " + formattedPath);
        } else {
            // SCANNED: Use OCR text (save as simple CSV-like with pages)
            String ocrText = textExtractor.extractText(pdf, type);
            try (FileWriter w = new FileWriter(formattedPath.toString())) {
                w.write(ocrText);
            }
        }
        return formattedPath;
    }

    // Convert NUMERIC PDFs into mixed CSV while normalizing table headers/subheaders and column values
    private void extractMixedContent(File pdfFile, String outputCsvPath) {
        logger.info("Extracting mixed content from PDF: " + pdfFile.getAbsolutePath());
        try (PDDocument document = Loader.loadPDF(pdfFile);
             FileWriter writer = new FileWriter(outputCsvPath)) {

            ObjectExtractor extractor = new ObjectExtractor(document);
            int pageCount = document.getNumberOfPages();
            SpreadsheetExtractionAlgorithm algo = new SpreadsheetExtractionAlgorithm();

            List<PagedTable> allTables = new ArrayList<>();
            List<PagedTextBlock> allTextBlocks = new ArrayList<>();

            for (int pageNum = 1; pageNum <= pageCount; pageNum++) {
                Page page = extractor.extract(pageNum);
                for (Table t : algo.extract(page)) if (isLikelyTable(t)) allTables.add(new PagedTable(t, pageNum));

                PositionalTextStripper stripper = new PositionalTextStripper();
                stripper.setStartPage(pageNum);
                stripper.setEndPage(pageNum);
                stripper.getText(document);
                for (TextBlock b : stripper.getTextBlocks()) if (!b.getText().trim().isEmpty()) allTextBlocks.add(new PagedTextBlock(b, pageNum));
            }

            List<List<PagedTable>> tableGroups = groupContinuousTables(allTables);

            for (int pageNum = 1; pageNum <= pageCount; pageNum++) {
                writer.append("### PAGE ").append(String.valueOf(pageNum)).append(" ###\n");
                final int p = pageNum;

                List<PagedTextBlock> pageTextBlocks = allTextBlocks.stream().filter(b -> b.pageNum == p).collect(Collectors.toList());

                List<TableRegion> tableRegions = new ArrayList<>();
                for (List<PagedTable> g : tableGroups) for (PagedTable pt : g) if (pt.pageNum == pageNum)
                    tableRegions.add(new TableRegion(pt.table.getTop(), pt.table.getBottom(), pt.table.getLeft(), pt.table.getRight()));

                List<PagedTextBlock> nonOverlapping = pageTextBlocks.stream()
                        .filter(block -> tableRegions.stream().noneMatch(r -> blocksOverlap(block.block, r)))
                        .collect(Collectors.toList());

                List<ContentElement> content = new ArrayList<>();
                for (PagedTextBlock b : nonOverlapping) content.add(ContentElement.text(b.block.getText(), b.block.getY()));

                for (int gi = 0; gi < tableGroups.size(); gi++) {
                    List<PagedTable> group = tableGroups.get(gi);
                    PagedTable first = group.get(0);
                    if (first.pageNum == pageNum) content.add(ContentElement.tableGroup(group, (float) first.table.getTop(), gi));
                }

                content.sort(Comparator.comparing(ContentElement::getY));

                for (ContentElement c : content) {
                    if (c.getType() == ContentType.TEXT) {
                        String t = c.getText().trim();
                        if (!t.isEmpty()) writer.append(TableSanitizer.escapeCell(t)).append("\n\n");
                    } else {
                        // NEW: Canonicalize columns within the table group using X positions
                        List<PagedTable> group = c.getTableGroup();
                        List<Double> canonCols = buildCanonicalColumns(group, 6.0); // tolerance in points
                        // Build canonical header from group using per-table bounds
                        List<String> canonHeader = buildCanonicalHeaderFromGroupWithBounds(group, canonCols);
                        // Map all group rows to canonical columns using per-table bounds
                        List<List<String>> canonRows = new ArrayList<>();
                        for (PagedTable pt : group) {
                            boolean collapsed = secondRowLooksLikeHeader(pt.table);
                            int dataStart = collapsed ? 2 : 1;
                            // bounds derived for this specific table yields better fit
                            List<Double> boundsPt = buildColumnBoundsFromCenters(java.util.Collections.singletonList(pt), canonCols);
                            for (int ri = dataStart; ri < pt.table.getRowCount(); ri++) {
                                List<technology.tabula.RectangularTextContainer> row = pt.table.getRows().get(ri);
                                List<String> mapped = mapRowToCanonicalByBounds(row, canonCols, boundsPt);
                                canonRows.add(mapped);
                            }
                        }
                        // Sanitize using TableProcessor to ensure widths and normalization
                        bfi.pdfextractor.bfipdfextractor.domain.model.Table dt =
                                new bfi.pdfextractor.bfipdfextractor.domain.model.Table(pdfFile.getName(), group.get(0).pageNum, canonHeader, canonRows);
                        dt = tableProcessor.sanitize(dt);
                        writer.append("--- TABLE BEGIN ---\n");
                        writeDomainTable(writer, dt);
                        writer.append("\n--- TABLE END ---\n\n");
                    }
                }
            }
            extractor.close();
        } catch (Exception e) {
            logger.error("Error extracting mixed content: " + e.getMessage(), e);
        }
    }

    // Build canonical columns by clustering all cell left positions across the group
    private List<Double> buildCanonicalColumns(List<PagedTable> group, double tolerance) {
        List<Double> positions = new ArrayList<>();
        int desired = majorityColCount(group);
        for (PagedTable pt : group) {
            Table t = pt.table;
            int maxRows = Math.min(t.getRowCount(), 8); // sample header + few rows
            for (int r = 0; r < maxRows; r++) {
                for (technology.tabula.RectangularTextContainer cell : t.getRows().get(r)) {
                    if (cell != null && cell.getText() != null && !cell.getText().trim().isEmpty()) {
                        double center = cell.getLeft() + cell.getWidth() / 2.0;
                        positions.add(center);
                    }
                }
            }
        }
        Collections.sort(positions);
        List<Double> clustered = new ArrayList<>();
        double current = Double.NaN;
        for (Double p : positions) {
            if (clustered.isEmpty()) {
                clustered.add(p);
                current = p;
            } else if (Math.abs(p - current) > tolerance) {
                clustered.add(p);
                current = p;
            }
        }
        // Adjust cluster count to desired
        if (desired > 0) {
            // Merge nearest gaps until size == desired
            while (clustered.size() > desired) {
                int mergeIdx = 0;
                double bestGap = Double.MAX_VALUE;
                for (int i = 1; i < clustered.size(); i++) {
                    double gap = clustered.get(i) - clustered.get(i - 1);
                    if (gap < bestGap) { bestGap = gap; mergeIdx = i; }
                }
                double merged = (clustered.get(mergeIdx) + clustered.get(mergeIdx - 1)) / 2.0;
                clustered.set(mergeIdx - 1, merged);
                clustered.remove(mergeIdx);
            }
            // If too few clusters, insert between largest gaps
            while (clustered.size() < desired && clustered.size() >= 1) {
                int splitIdx = 0;
                double largestGap = -1;
                for (int i = 1; i < clustered.size(); i++) {
                    double gap = clustered.get(i) - clustered.get(i - 1);
                    if (gap > largestGap) { largestGap = gap; splitIdx = i; }
                }
                if (largestGap <= 0) break;
                double inserted = (clustered.get(splitIdx) + clustered.get(splitIdx - 1)) / 2.0;
                clustered.add(splitIdx, inserted);
            }
        }
        return clustered;
    }

    // Compute column boundaries (size N+1) from canonical centers and group horizontal extents
    private List<Double> buildColumnBoundsFromCenters(List<PagedTable> group, List<Double> centers) {
        double minLeft = Double.POSITIVE_INFINITY, maxRight = Double.NEGATIVE_INFINITY;
        for (PagedTable pt : group) {
            Table t = pt.table;
            for (List<technology.tabula.RectangularTextContainer> row : t.getRows()) {
                for (technology.tabula.RectangularTextContainer cell : row) {
                    if (cell == null) continue;
                    minLeft = Math.min(minLeft, cell.getLeft());
                    maxRight = Math.max(maxRight, cell.getLeft() + cell.getWidth());
                }
            }
        }
        if (centers.isEmpty()) return List.of(minLeft, maxRight);
        List<Double> bounds = new ArrayList<>();
        Collections.sort(centers);
        for (int i = 0; i <= centers.size(); i++) {
            if (i == 0) {
                double first = centers.get(0);
                double next = centers.size() > 1 ? centers.get(1) : first + 1.0;
                double halfGap = (next - first) / 2.0;
                bounds.add(Math.max(minLeft, first - halfGap));
            } else if (i == centers.size()) {
                double last = centers.get(centers.size() - 1);
                double prev = centers.size() > 1 ? centers.get(centers.size() - 2) : last - 1.0;
                double halfGap = (last - prev) / 2.0;
                bounds.add(Math.max(bounds.get(bounds.size() - 1) + 0.1, Math.min(maxRight, last + halfGap)));
            } else {
                bounds.add((centers.get(i - 1) + centers.get(i)) / 2.0);
            }
        }
        // Ensure strictly increasing bounds
        for (int i = 1; i < bounds.size(); i++) if (bounds.get(i) <= bounds.get(i - 1)) bounds.set(i, bounds.get(i - 1) + 0.1);
        return bounds;
    }

    // Compose a canonical header using boundary-based mapping to mitigate misalignment
    private List<String> buildCanonicalHeaderFromGroupWithBounds(List<PagedTable> group, List<Double> canonCols) {
        Map<Integer, String> bestByCol = new HashMap<>();
        for (PagedTable pt : group) {
            Table t = pt.table;
            boolean collapsed = secondRowLooksLikeHeader(t);
            List<String> h = extractHeader(t, collapsed);
            for (int i = 0; i < h.size(); i++) if (isValueLike(h.get(i))) h.set(i, "");
            // bounds per table improves header mapping as well
            List<Double> boundsPt = buildColumnBoundsFromCenters(java.util.Collections.singletonList(pt), canonCols);
            List<technology.tabula.RectangularTextContainer> r0 = t.getRows().isEmpty() ? new ArrayList<>() : t.getRows().get(0);
            List<String> mapped = mapRowToCanonicalByBounds(r0, canonCols, boundsPt);
            for (int i = 0; i < mapped.size(); i++) if (isValueLike(mapped.get(i))) mapped.set(i, "");
            if (collapsed && t.getRowCount() > 1) {
                List<technology.tabula.RectangularTextContainer> r1 = t.getRows().get(1);
                List<String> mapped2 = mapRowToCanonicalByBounds(r1, canonCols, boundsPt);
                for (int i = 0; i < mapped2.size(); i++) if (isValueLike(mapped2.get(i))) mapped2.set(i, "");
                for (int i = 0; i < canonCols.size(); i++) {
                    String v = joinHeaderTokens(mapped.get(i), mapped2.get(i));
                    updateBest(bestByCol, i, v);
                }
            } else {
                for (int i = 0; i < canonCols.size(); i++) updateBest(bestByCol, i, mapped.get(i));
            }
            for (int i = 0; i < Math.min(h.size(), canonCols.size()); i++) updateBest(bestByCol, i, h.get(i));
        }
        List<String> header = new ArrayList<>();
        for (int i = 0; i < canonCols.size(); i++) header.add(bestByCol.getOrDefault(i, ""));
        // Normalize whitespace
        for (int i = 0; i < header.size(); i++) header.set(i, header.get(i) == null ? "" : header.get(i).trim().replaceAll("\\s+", " "));
        return header;
    }

    // Helper: determine majority col count across group
    private int majorityColCount(List<PagedTable> group) {
        Map<Integer, Integer> freq = new HashMap<>();
        for (PagedTable pt : group) freq.merge(pt.table.getColCount(), 1, Integer::sum);
        int best = 0, bestFreq = -1;
        for (Map.Entry<Integer, Integer> e : freq.entrySet()) {
            if (e.getValue() > bestFreq || (e.getValue() == bestFreq && e.getKey() > best)) {
                best = e.getKey(); bestFreq = e.getValue();
            }
        }
        if (best <= 0) best = group.isEmpty() ? 0 : group.get(0).table.getColCount();
        return best;
    }

    // Map a Tabula row to canonical columns using maximum horizontal overlap with column boundaries
    private List<String> mapRowToCanonicalByBounds(List<technology.tabula.RectangularTextContainer> row, List<Double> canonCols, List<Double> bounds) {
        List<String> out = new ArrayList<>(Collections.nCopies(canonCols.size(), ""));
        for (technology.tabula.RectangularTextContainer cell : row) {
            if (cell == null) continue;
            String text = cell.getText();
            if (text == null) text = "";
            text = text.trim();
            if (text.isEmpty()) continue;
            double left = cell.getLeft();
            double right = cell.getLeft() + cell.getWidth();
            int bestIdx = -1;
            double bestOverlap = -1.0;
            for (int i = 0; i < canonCols.size(); i++) {
                double bL = bounds.get(i);
                double bR = bounds.get(i + 1);
                double overlap = Math.max(0, Math.min(right, bR) - Math.max(left, bL));
                if (overlap > bestOverlap) { bestOverlap = overlap; bestIdx = i; }
            }
            // Fallback: if no positive overlap (cell slightly outside bounds), use nearest center
            if (bestIdx < 0 || bestOverlap <= 0) {
                double center = cell.getLeft() + cell.getWidth() / 2.0;
                bestIdx = nearestIndex(canonCols, center);
            }
            String cur = out.get(bestIdx);
            if (cur.isEmpty() || text.length() > cur.length()) out.set(bestIdx, text);
        }
        return out;
    }

    // --- Helper types for mixed-content extraction ---
    private static class PagedTable {
        final technology.tabula.Table table; final int pageNum;
        PagedTable(technology.tabula.Table table, int pageNum) { this.table = table; this.pageNum = pageNum; }
    }
    private static class PagedTextBlock {
        final TextBlock block; final int pageNum;
        PagedTextBlock(TextBlock block, int pageNum) { this.block = block; this.pageNum = pageNum; }
    }
    private static class TableRegion {
        final double top, bottom, left, right;
        TableRegion(double top, double bottom, double left, double right) { this.top = top; this.bottom = bottom; this.left = left; this.right = right; }
    }
    private enum ContentType { TEXT, TABLE_GROUP }
    private static class ContentElement {
        private final ContentType type;
        private final String text;
        private final float y;
        private final List<PagedTable> tableGroup;
        private final int groupIndex;
        private ContentElement(ContentType type, String text, float y, List<PagedTable> tableGroup, int groupIndex) {
            this.type = type; this.text = text; this.y = y; this.tableGroup = tableGroup; this.groupIndex = groupIndex;
        }
        static ContentElement text(String text, float y) { return new ContentElement(ContentType.TEXT, text, y, null, -1); }
        static ContentElement tableGroup(List<PagedTable> group, float y, int index) { return new ContentElement(ContentType.TABLE_GROUP, null, y, group, index); }
        ContentType getType() { return type; }
        String getText() { return text; }
        float getY() { return y; }
        List<PagedTable> getTableGroup() { return tableGroup; }
    }

    private static class TextBlock {
        private final String text;
        private final float x, y, width, height;
        TextBlock(String text, float x, float y, float width, float height) {
            this.text = text; this.x = x; this.y = y; this.width = width; this.height = height;
        }
        String getText() { return text; }
        float getX() { return x; }
        float getY() { return y; }
        float getWidth() { return width; }
        float getHeight() { return height;
        }
    }

    private static class PositionalTextStripper extends PDFTextStripper {
        private final List<TextBlock> blocks = new ArrayList<>();
        PositionalTextStripper() throws IOException { super(); }
        List<TextBlock> getTextBlocks() { return blocks; }
        @Override
        protected void writeString(String text, List<TextPosition> textPositions) throws IOException {
            if (text == null || text.trim().isEmpty() || textPositions == null || textPositions.isEmpty()) return;
            float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
            for (TextPosition tp : textPositions) {
                float x = tp.getXDirAdj();
                float y = tp.getYDirAdj();
                float w = tp.getWidthDirAdj();
                float h = tp.getHeightDir();
                minX = Math.min(minX, x);
                minY = Math.min(minY, y - h);
                maxX = Math.max(maxX, x + w);
                maxY = Math.max(maxY, y);
            }
            float width = Math.max(0, maxX - minX);
            float height = Math.max(0, maxY - minY);
            blocks.add(new TextBlock(text, minX, minY, width, height));
        }
    }

    // isLikelyTable already exists below
    private static boolean isLikelyTable(technology.tabula.Table table) {
        return table != null && table.getRowCount() >= 2 && table.getColCount() >= 2;
    }

    // Helper: keep longest non-empty candidate per canonical column
    private void updateBest(Map<Integer, String> bestByCol, int idx, String candidate) {
        if (candidate == null) return;
        String cand = candidate.trim();
        if (cand.isEmpty()) return;
        String cur = bestByCol.get(idx);
        if (cur == null || cand.length() > cur.length()) bestByCol.put(idx, cand);
    }

    // Map a Tabula row to canonical columns by nearest cell center
    private List<String> mapRowToCanonical(List<technology.tabula.RectangularTextContainer> row, List<Double> canonCols) {
        // replaced by boundary-based version to improve alignment
        return mapRowToCanonicalByBounds(row, canonCols, buildColumnBoundsFromCenters(List.of(), canonCols));
    }

    // Helper: index of closest canonical column center to x
    private int nearestIndex(List<Double> cols, double x) {
        int best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < cols.size(); i++) {
            double d = Math.abs(cols.get(i) - x);
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    // Value-like tokens (numbers, dates, amounts, codes) to exclude from headers
    private boolean isValueLike(String s) {
        if (s == null) return false;
        String v = s.trim();
        if (v.isEmpty()) return false;
        if (v.matches("^[\\p{Sc}\\-+()\\s]*\\d[\\d,./:\\-\\s]*%?$")) return true;
        int digits = 0, letters = 0;
        for (char ch : v.toCharArray()) {
            if (Character.isDigit(ch)) digits++;
            else if (Character.isLetter(ch)) letters++;
        }
        return digits > 0 && digits >= letters;
    }

    private double alphaRatio(String s) {
        if (s == null) return 0.0;
        int letters = 0, total = 0;
        for (char ch : s.toCharArray()) {
            if (Character.isLetter(ch)) letters++;
            if (!Character.isWhitespace(ch)) total++;
        }
        return total == 0 ? 0.0 : (double) letters / total;
    }

    // Helper to check if a text block overlaps a table region (used to filter narrative text)
    private static boolean blocksOverlap(TextBlock b, TableRegion r) {
        float bLeft = b.getX();
        float bRight = b.getX() + b.getWidth();
        float bTop = b.getY();
        float bBottom = b.getY() + b.getHeight();
        float rLeft = (float) r.left, rRight = (float) r.right, rTop = (float) r.top, rBottom = (float) r.bottom;
        boolean noOverlap = bRight < rLeft || bLeft > rRight || bBottom < rTop || bTop > rBottom;
        return !noOverlap;
    }

    // Group tables that are likely continuations across consecutive pages
    private static List<List<PagedTable>> groupContinuousTables(List<PagedTable> allTables) {
        List<List<PagedTable>> groups = new ArrayList<>();
        if (allTables.isEmpty()) return groups;
        List<PagedTable> current = new ArrayList<>();
        current.add(allTables.get(0));
        groups.add(current);
        for (int i = 1; i < allTables.size(); i++) {
            PagedTable prev = allTables.get(i - 1);
            PagedTable cur = allTables.get(i);
            boolean consecutive = cur.pageNum == prev.pageNum + 1;
            boolean continuous = isLikelyContinuation(prev.table, cur.table);
            if (consecutive && continuous) current.add(cur);
            else {
                current = new ArrayList<>();
                current.add(cur);
                groups.add(current);
            }
        }
        return groups;
    }

    private static boolean isLikelyContinuation(technology.tabula.Table t1, technology.tabula.Table t2) {
        int c1 = t1.getColCount(), c2 = t2.getColCount();
        if (c1 != c2 || c1 < 2) return false;
        return true; // minimal heuristic; can be improved using column positions
    }

    // Join header tokens from two lines, filtering value-like entries
    private String joinHeaderTokens(String a, String b) {
        a = (a == null ? "" : a.trim());
        b = (b == null ? "" : b.trim());
        if (isValueLike(a)) a = "";
        if (isValueLike(b)) b = "";
        if (a.isEmpty()) return b;
        if (b.isEmpty()) return a;
        if (b.equalsIgnoreCase(a)) return a;
        return (a + " " + b).trim().replaceAll("\\s+", " ");
    }

    // Heuristic: treat second row as subheader only if it is text-heavy (alphabetic) and not numeric-like
    private boolean secondRowLooksLikeHeader(Table tab) {
        if (tab.getRowCount() < 2) return false;
        List<String> r0 = toStringRow(tab.getRows().get(0));
        List<String> r1 = toStringRow(tab.getRows().get(1));
        if (r0.isEmpty() || r1.isEmpty() || r0.size() != r1.size()) return false;
        int texty = 0, considered = 0;
        for (String s : r1) {
            if (s == null) continue;
            String v = s.trim();
            if (v.isEmpty()) continue;
            considered++;
            if (!isValueLike(v) && alphaRatio(v) >= 0.5) texty++;
        }
        if (considered == 0) return false;
        return (double) texty / considered >= 0.6;
    }

    private List<String> extractHeader(Table tab, boolean collapsedTwoRows) {
        List<String> r0 = toStringRow(tab.getRows().get(0));
        if (collapsedTwoRows) {
            List<String> r1 = toStringRow(tab.getRows().get(1));
            List<String> out = new ArrayList<>(r0.size());
            for (int i = 0; i < r0.size(); i++) {
                String a = r0.get(i) == null ? "" : r0.get(i).trim();
                String b = i < r1.size() && r1.get(i) != null ? r1.get(i).trim() : "";
                out.add((a + " " + b).trim().replaceAll("\\s+", " "));
            }
            return out;
        }
        return r0;
    }

    private List<List<String>> extractRows(Table tab, boolean collapsedTwoRows) {
        int start = collapsedTwoRows ? 2 : 1;
        List<List<String>> rows = new ArrayList<>();
        for (int i = start; i < tab.getRowCount(); i++) rows.add(toStringRow(tab.getRows().get(i)));
        return rows;
    }

    private List<String> toStringRow(List<technology.tabula.RectangularTextContainer> row) {
        List<String> out = new ArrayList<>(row.size());
        for (technology.tabula.RectangularTextContainer cell : row) out.add(cell != null ? cell.getText() : "");
        return out;
    }

    private void writeDomainTable(Appendable out, bfi.pdfextractor.bfipdfextractor.domain.model.Table t) throws IOException {
        writeCsvLine(out, t.getHeader());
        for (List<String> row : t.getRows()) writeCsvLine(out, row);
    }

    private void writeCsvLine(Appendable out, List<String> cells) throws IOException {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) out.append(',');
            out.append(TableSanitizer.escapeCell(cells.get(i)));
        }
        out.append('\n');
    }
}
