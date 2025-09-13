package bfi.pdfextractor.bfipdfextractor.application.ports.in;

import org.springframework.web.multipart.MultipartFile;

public interface PdfExtractionUseCase {
    byte[] extractTables(MultipartFile pdfFile) throws Exception;
}