package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier.PDFType;
import java.io.File;

public interface TextExtractor {
    String extractText(File pdf, PDFType type) throws Exception;
}