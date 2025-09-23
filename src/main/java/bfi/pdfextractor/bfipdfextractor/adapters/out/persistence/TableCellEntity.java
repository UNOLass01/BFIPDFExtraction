package bfi.pdfextractor.bfipdfextractor.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Entity
@Table(name = "table_cells")
@Data
@NoArgsConstructor
public class TableCellEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false)
    private String documentId;

    @Column(name = "page_number", nullable = false)
    private int pageNumber;

    @Column(name = "table_index", nullable = false)
    private int tableIndex;

    @Column(name = "row_index", nullable = false)
    private int rowIndex;

    @Column(name = "column_index", nullable = false)
    private int columnIndex;

    @Column(name = "cell_value", columnDefinition = "TEXT")
    private String cellValue;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public TableCellEntity(String documentId, int pageNumber, int tableIndex,
                          int rowIndex, int columnIndex, String cellValue) {
        this.documentId = documentId;
        this.pageNumber = pageNumber;
        this.tableIndex = tableIndex;
        this.rowIndex = rowIndex;
        this.columnIndex = columnIndex;
        this.cellValue = cellValue;
    }
}
