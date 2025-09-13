package bfi.pdfextractor.bfipdfextractor.domain.model;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor(force = true)
@EqualsAndHashCode(of = {"sourceName", "pageNumber"})
public class Table {
    private final String sourceName;
    private final int pageNumber;
    private List<String> header;
    private final List<List<String>> rows;

    public Table(String sourceName, int pageNumber, List<String> header, List<List<String>> rows) {
        this.sourceName = sourceName;
        this.pageNumber = pageNumber;
        this.header = (header != null) ? new ArrayList<>(header) : new ArrayList<>();
        this.rows = (rows != null) ? new ArrayList<>(rows) : new ArrayList<>();
    }

    public List<String> getHeader() { return header; }
    public void setHeader(List<String> header) { this.header = header; }
    public List<List<String>> getRows() { return rows; }
    public int getColumnCount() { return header != null ? header.size() : (rows.isEmpty() ? 0 : rows.get(0).size()); }
}