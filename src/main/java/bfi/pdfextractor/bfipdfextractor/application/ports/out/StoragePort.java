package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Path;

public interface StoragePort {
    Path resolve(Path baseDir, String filename) throws IOException;
    OutputStream openWrite(Path target) throws IOException;
    InputStream openRead(Path target) throws IOException;
    boolean deleteIfExists(Path target) throws IOException;
}