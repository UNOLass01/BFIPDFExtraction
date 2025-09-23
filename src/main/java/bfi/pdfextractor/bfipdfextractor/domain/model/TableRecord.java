package bfi.pdfextractor.bfipdfextractor.domain.model;

import lombok.Data;
import java.time.Instant;
import java.util.List;

@Data
public class TableRecord {
    private Long id;
    private String documentId;
    private int pageNumber;
    private int tableIndex;
    private List<List<String>> tableData;
    private Instant createdAt;
    private int rowCount;
    private int columnCount;
}