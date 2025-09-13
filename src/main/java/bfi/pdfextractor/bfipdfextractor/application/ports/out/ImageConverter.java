package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import java.io.File;
import java.nio.file.Path;
import java.util.List;

public interface ImageConverter {
    List<Path> toImages(File pdf, Path tempDir) throws Exception;
}