package bfi.pdfextractor.bfipdfextractor.adapters.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TableDataRepository extends JpaRepository<TableDataEntity, Long> {
    List<TableDataEntity> findByDocumentIdOrderByPageNumberAscTableIndexAsc(String documentId);

    @Modifying
    @Query("DELETE FROM TableDataEntity t WHERE t.documentId = :documentId")
    void deleteByDocumentId(@Param("documentId") String documentId);

    boolean existsByDocumentId(String documentId);
}