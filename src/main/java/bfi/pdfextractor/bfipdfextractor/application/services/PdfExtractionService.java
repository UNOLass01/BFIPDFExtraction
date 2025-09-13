// File: src/main/java/bfi/pdfextractor/bfipdfextractor/application/services/PdfExtractionService.java
package bfi.pdfextractor.bfipdfextractor.application.services;

import bfi.pdfextractor.bfipdfextractor.application.ports.in.PdfExtractionUseCase;
import lombok.RequiredArgsConstructor;
import org.apache.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Service
@RequiredArgsConstructor
public class PdfExtractionService implements PdfExtractionUseCase {
    private static final Logger logger = Logger.getLogger(PdfExtractionService.class);

    private final PDFProcessingPipeline pipeline;

    @Value("${app.output.dir:output}")
    private Path tempOutputDir;

    @Override
    public byte[] extractTables(MultipartFile pdfFile) throws Exception {
        File pdf = convertToFile(pdfFile);
        Path csvPath = null;
        try {
            csvPath = pipeline.execute(pdf, tempOutputDir);
            byte[] csvBytes = Files.readAllBytes(csvPath);
            logger.info("Processed PDF " + pdf.getName() + " to mixed CSV " + csvPath.getFileName());
            return csvBytes;
        } finally {
            if (pdf.exists()) {
                Files.deleteIfExists(pdf.toPath());
            }
            if (csvPath != null && Files.exists(csvPath)) {
                Files.deleteIfExists(csvPath);
            }
        }
    }

    private File convertToFile(MultipartFile file) throws IOException {
        File convFile = new File(System.getProperty("java.io.tmpdir") + "/" + file.getOriginalFilename());
        file.transferTo(convFile);
        return convFile;
    }
}