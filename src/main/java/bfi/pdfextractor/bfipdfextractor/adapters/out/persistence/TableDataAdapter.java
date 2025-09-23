package bfi.pdfextractor.bfipdfextractor.adapters.out.persistence;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableDataPort;
import bfi.pdfextractor.bfipdfextractor.domain.model.TableRecord;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class TableDataAdapter implements TableDataPort {
    private final TableDataRepository repository;

    @Override
    @Transactional
    public void saveTableData(String documentId, int pageNumber, int tableIndex, List<List<String>> tableData) {
        log.info("Saving table data for document: {}, page: {}, table: {}", documentId, pageNumber, tableIndex);

        TableDataEntity entity = new TableDataEntity();
        entity.setDocumentId(documentId);
        entity.setPageNumber(pageNumber);
        entity.setTableIndex(tableIndex);
        entity.setTableData(tableData);

        repository.save(entity);
        log.info("Table data saved with ID: {}", entity.getId());
    }

    @Override
    public List<TableRecord> getTablesByDocument(String documentId) {
        return repository.findByDocumentIdOrderByPageNumberAscTableIndexAsc(documentId)
                .stream()
                .map(this::toTableRecord)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void deleteTablesByDocument(String documentId) {
        repository.deleteByDocumentId(documentId);
        log.info("Deleted all tables for document: {}", documentId);
    }

    private TableRecord toTableRecord(TableDataEntity entity) {
        TableRecord record = new TableRecord();
        record.setId(entity.getId());
        record.setDocumentId(entity.getDocumentId());
        record.setPageNumber(entity.getPageNumber());
        record.setTableIndex(entity.getTableIndex());
        record.setTableData(entity.getTableData());
        record.setCreatedAt(entity.getCreatedAt());
        record.setRowCount(entity.getRowCount());
        record.setColumnCount(entity.getColumnCount());
        return record;
    }
}