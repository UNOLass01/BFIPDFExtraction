package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.Table;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public interface TableWriter {
    void writeCSV(List<Table> tables, Path outFile) throws Exception;

    void write(Appendable writer, technology.tabula.Table table) throws IOException;
}