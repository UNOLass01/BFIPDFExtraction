package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableProcessor;
import bfi.pdfextractor.bfipdfextractor.domain.model.Table;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
@Slf4j
public class TableSanitizer implements TableProcessor {
    @Override
    public Table sanitize(Table table) {
        List<String> header = normalizeHeader(table.getHeader());
        int cols = Math.max(header.size(), inferMaxCols(table));
        if (cols > header.size()) {
            List<String> padded = new ArrayList<>(header);
            while (padded.size() < cols) padded.add("");
            header = padded;
        }
        table.setHeader(header);
        List<List<String>> fixedRows = new ArrayList<>();
        for (List<String> r : table.getRows()) fixedRows.add(normalizeRow(r, cols));
        table.getRows().clear();
        table.getRows().addAll(fixedRows);
        log.debug("Sanitized table from page {}: {} cols, {} rows", table.getPageNumber(), cols, table.getRows().size());
        return table;
    }

    @Override
    public List<Table> sanitizeAll(List<Table> tables) {
        List<Table> out = new ArrayList<>();
        for (Table t : tables) out.add(sanitize(t));
        return out;
    }

    @Override
    public List<Table> mergeContinuations(List<Table> tables) {
        if (tables.isEmpty()) return tables;
        // Assume tables arrive in page order.
        List<Table> result = new ArrayList<>();
        Table current = null;
        List<String> canonical = null;
        for (Table t : tables) {
            t = sanitize(t);
            if (current == null) {
                current = t;
                canonical = new ArrayList<>(current.getHeader());
                result.add(current);
                continue;
            }
            if (isContinuation(canonical, t.getHeader())) {
                // align t to canonical and append rows
                List<Integer> indexMap = buildIndexMap(canonical, t.getHeader());
                for (List<String> row : t.getRows()) {
                    result.get(result.size()-1).getRows().add(remapRow(row, indexMap, canonical.size()));
                }
                log.debug("Merged continuation table from page {} into current", t.getPageNumber());
            } else {
                current = t;
                canonical = new ArrayList<>(current.getHeader());
                result.add(current);
            }
        }
        log.info("Merged {} tables into {} final tables", tables.size(), result.size());
        return result;
    }

    private int inferMaxCols(Table t) {
        int m = t.getHeader() != null ? t.getHeader().size() : 0;
        for (List<String> r : t.getRows()) m = Math.max(m, r.size());
        return m;
    }

    public List<String> normalizeHeader(List<String> header) {
        if (header == null) return new ArrayList<>();
        return header.stream()
                .map(s -> s == null ? "" : s.trim().replaceAll("\\s+", " "))
                .collect(Collectors.toList());
    }

    public List<String> normalizeRow(List<String> row, int targetCols) {
        List<String> out = new ArrayList<>();
        if (row != null) {
            for (String s : row) out.add(s == null ? "" : s.trim());
        }
        // Preserve leading empty first cell; never left-shift
        while (out.size() < targetCols) out.add("");
        if (out.size() > targetCols) out = new ArrayList<>(out.subList(0, targetCols));
        return out;
    }

    private boolean isContinuation(List<String> canonical, List<String> header) {
        if (canonical == null || header == null) return false;
        if (canonical.equals(header)) return true;
        double sim = headerSimilarity(canonical, header);
        return sim >= 0.8; // threshold
    }

    private double headerSimilarity(List<String> a, List<String> b) {
        int n = Math.max(a.size(), b.size());
        if (n == 0) return 1.0;
        int matches = 0;
        for (int i = 0; i < n; i++) {
            String sa = i < a.size() ? norm(a.get(i)) : "";
            String sb = i < b.size() ? norm(b.get(i)) : "";
            if (tokenEq(sa, sb)) matches++;
        }
        return (double) matches / n;
    }

    private String norm(String s) { return (s == null ? "" : s.toLowerCase().replaceAll("\\s+", " ").trim()); }
    private boolean tokenEq(String a, String b) {
        if (a.equals(b)) return true;
        // simple containment handles e.g. "Total Amount" vs "Amount Total"
        return !a.isEmpty() && !b.isEmpty() && (a.contains(b) || b.contains(a));
    }

    private List<Integer> buildIndexMap(List<String> canonical, List<String> header) {
        List<Integer> map = new ArrayList<>();
        for (String col : canonical) {
            map.add(findIndex(header, col));
        }
        return map;
    }

    private int findIndex(List<String> header, String col) {
        String ncol = norm(col);
        for (int i = 0; i < header.size(); i++) if (norm(header.get(i)).equals(ncol)) return i;
        for (int i = 0; i < header.size(); i++) if (tokenEq(norm(header.get(i)), ncol)) return i;
        return -1; // missing column on this page
    }

    private List<String> remapRow(List<String> row, List<Integer> indexMap, int targetCols) {
        List<String> out = new ArrayList<>(Collections.nCopies(targetCols, ""));
        for (int target = 0; target < indexMap.size(); target++) {
            int src = indexMap.get(target);
            if (src >= 0 && src < row.size()) out.set(target, row.get(src));
            else out.set(target, ""); // preserve empties instead of shifting
        }
        return out;
    }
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

    public static String escapeCell(String cell) {
        if (cell == null) return "";
        if (cell.contains(",") || cell.contains("\"") || cell.contains("\n")) {
            return "\"" + cell.replace("\"", "\"\"") + "\"";
        }
        return cell;
    }
}