package bfi.pdfextractor.bfipdfextractor.adapters.in.web;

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
import org.springframework.http.HttpStatus;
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
@Tag(name = "PDF Extraction", description = "Extract tables from PDFs to CSV")
@Slf4j
@RequiredArgsConstructor
@Validated
public class PdfExtractionController {
    private final PdfExtractionUseCase useCase;

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Extract tables from PDF", description = "Classifies PDF, extracts tables, sanitizes/merges, and returns CSV content")
    public ResponseEntity<Resource> extractTables(@RequestParam("file") @Valid MultipartFile file,
                                                  @RequestParam(defaultValue = "NUMERIC") DocumentClassifier.PDFType typeHint) {
        try {
            validatePdf(file);
            byte[] csvBytes = useCase.extractTables(file);
            ByteArrayResource resource = new ByteArrayResource(csvBytes);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=extracted_tables.csv")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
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