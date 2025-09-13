package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import java.io.File;

public interface DocumentClassifier {
    enum PDFType { NUMERIC, SCANNED }
    PDFType classify(File pdf) throws Exception;
}