package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.Table;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier.PDFType;
import java.io.File;
import java.util.List;

public interface TableExtractor {
    List<Table> extractTables(File pdf, PDFType type) throws Exception;
}