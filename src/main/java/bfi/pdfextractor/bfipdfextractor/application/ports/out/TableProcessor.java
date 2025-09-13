package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.Table;
import java.util.List;

public interface TableProcessor {
    Table sanitize(Table table);
    List<Table> sanitizeAll(List<Table> tables);
    List<Table> mergeContinuations(List<Table> tables);
}