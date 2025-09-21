package bfi.pdfextractor.bfipdfextractor.application.ports.in;

import bfi.pdfextractor.bfipdfextractor.domain.model.DocumentExtractionResult;
import bfi.pdfextractor.bfipdfextractor.application.ports.in.ExtractionResult;
import org.springframework.web.multipart.MultipartFile;

public interface PdfExtractionUseCase {
    /**
     * Legacy method - extract content from PDF and return serialized result for download.
     * Application service orchestrates extraction and serialization via ports.
     */
    ExtractionResult extractPDF(MultipartFile pdfFile) throws Exception;

    /**
     * New domain-oriented method that returns structured extraction results
     */
    DocumentExtractionResult extractContent(MultipartFile pdfFile) throws Exception;
}