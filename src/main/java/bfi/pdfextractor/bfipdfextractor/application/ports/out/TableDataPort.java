package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.TableRecord;

import java.util.List;

public interface TableDataPort {
    void saveTableData(String documentId, int pageNumber, int tableIndex, List<List<String>> tableData);
    List<TableRecord> getTablesByDocument(String documentId);
    void deleteTablesByDocument(String documentId);
}