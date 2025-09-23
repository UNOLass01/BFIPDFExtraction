package bfi.pdfextractor.bfipdfextractor.adapters.out.persistence;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "extracted_tables")
@Data
@NoArgsConstructor
public class TableDataEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "document_id", nullable = false)
    private String documentId;

    @Column(name = "page_number", nullable = false)
    private int pageNumber;

    @Column(name = "table_index", nullable = false)
    private int tableIndex;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "table_data", columnDefinition = "json")
    private List<List<String>> tableData;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "row_count")
    private int rowCount;

    @Column(name = "column_count")
    private int columnCount;

    @PrePersist
    public void calculateDimensions() {
        if (tableData != null && !tableData.isEmpty()) {
            this.rowCount = tableData.size();
            this.columnCount = tableData.get(0).size();
        }
    }
}