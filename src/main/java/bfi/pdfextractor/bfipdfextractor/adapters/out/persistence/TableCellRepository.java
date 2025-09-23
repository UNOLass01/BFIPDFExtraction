package bfi.pdfextractor.bfipdfextractor.adapters.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TableCellRepository extends JpaRepository<TableCellEntity, Long> {

    /**
     * Find all cells for a specific document ordered by page, table, row, and column
     */
    List<TableCellEntity> findByDocumentIdOrderByPageNumberAscTableIndexAscRowIndexAscColumnIndexAsc(String documentId);

    /**
     * Find all cells for a specific table
     */
    List<TableCellEntity> findByDocumentIdAndPageNumberAndTableIndexOrderByRowIndexAscColumnIndexAsc(
            String documentId, int pageNumber, int tableIndex);

    /**
     * Delete all cells for a specific document
     */
    @Modifying
    @Query("DELETE FROM TableCellEntity t WHERE t.documentId = :documentId")
    void deleteByDocumentId(@Param("documentId") String documentId);

    /**
     * Get distinct table info for a document
     */
    @Query("SELECT DISTINCT t.documentId, t.pageNumber, t.tableIndex, " +
           "MAX(t.rowIndex) + 1 as rowCount, MAX(t.columnIndex) + 1 as columnCount " +
           "FROM TableCellEntity t WHERE t.documentId = :documentId " +
           "GROUP BY t.documentId, t.pageNumber, t.tableIndex " +
           "ORDER BY t.pageNumber, t.tableIndex")
    List<Object[]> getTableInfoByDocumentId(@Param("documentId") String documentId);
}
