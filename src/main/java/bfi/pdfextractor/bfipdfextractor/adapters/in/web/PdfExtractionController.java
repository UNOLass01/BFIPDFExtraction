package bfi.pdfextractor.bfipdfextractor.adapters.in.web;

import bfi.pdfextractor.bfipdfextractor.application.ports.in.ExtractionResult;
import bfi.pdfextractor.bfipdfextractor.application.ports.in.PdfExtractionUseCase;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier;
import bfi.pdfextractor.bfipdfextractor.exceptions.PdfProcessingException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/pdf")
@Tag(name = "PDF Extraction & Database Storage", description = "Extract tables from PDFs to CSV/text and automatically save tables to database")
@Slf4j
@RequiredArgsConstructor
@Validated
public class PdfExtractionController {
    private final PdfExtractionUseCase useCase;

    @PostMapping(value = "/extractPDF", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(
        summary = "Extract PDF and save tables to database",
        description = "Classifies PDF, extracts tables, saves tables to database automatically, and returns CSV content or OCR text for scanned PDFs. Tables are stored in database with auto-generated document ID."
    )
    public ResponseEntity<Resource> extractPDF(@RequestParam("file") @Valid MultipartFile file) {
        try {
            validatePdf(file);
            ExtractionResult result = useCase.extractPDF(file);
            ByteArrayResource resource = new ByteArrayResource(result.getData());

            log.info("PDF processed successfully: {} - Tables automatically saved to database",
                    file.getOriginalFilename());

            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + result.getFilename())
                    .contentType(result.getMediaType())
                    .body(resource);
        } catch (Exception e) {
            log.error("PDF extraction failed for {}", file.getOriginalFilename(), e);
            throw new PdfProcessingException("Extraction failed: " + e.getMessage());
        }
    }

    private void validatePdf(MultipartFile file) {
        if (file.isEmpty()) throw new IllegalArgumentException("File is empty");
        if (!"application/pdf".equals(file.getContentType())) throw new IllegalArgumentException("Only PDFs allowed");
    }
}