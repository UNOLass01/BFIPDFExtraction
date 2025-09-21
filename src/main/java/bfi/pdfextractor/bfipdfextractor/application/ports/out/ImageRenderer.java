package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

public interface ImageRenderer {
    List<Path> convertDocumentToImages(File pdf, Path tempDir) throws Exception;
}