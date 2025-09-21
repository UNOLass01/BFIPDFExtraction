package bfi.pdfextractor.bfipdfextractor.adapters.out.storage;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.StoragePort;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.*;

@Component
public class FilesystemStorageAdapter implements StoragePort {

    @Override
    public Path resolve(Path baseDir, String filename) throws IOException {
        Path dir = (baseDir == null) ? Paths.get(System.getProperty("java.io.tmpdir")) : baseDir;
        Files.createDirectories(dir);
        return dir.resolve(filename);
    }

    @Override
    public OutputStream openWrite(Path target) throws IOException {
        if (target.getParent() != null) Files.createDirectories(target.getParent());
        return Files.newOutputStream(target, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    @Override
    public InputStream openRead(Path target) throws IOException {
        return Files.newInputStream(target, StandardOpenOption.READ);
    }

    @Override
    public boolean deleteIfExists(Path target) throws IOException {
        return Files.deleteIfExists(target);
    }
}