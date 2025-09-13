package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.Table;
import java.nio.file.Path;
import java.util.List;

public interface TableWriter {
    void writeCSV(List<Table> tables, Path outFile) throws Exception;
}