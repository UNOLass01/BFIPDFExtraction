package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier.PDFType;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.ImageRenderer;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TextExtractor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.sourceforge.tess4j.ITesseract;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.TesseractException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class PDFTextExtractor implements TextExtractor {
    private final ImageRenderer imageConverter;

    @Value("${ocr.tessdata.path:src/main/resources/tessdata}")
    private String tessdataPath;

    @Override
    public String extractText(File pdf, PDFType type) throws Exception {
        if (type == PDFType.NUMERIC) {
            try (PDDocument doc = Loader.loadPDF(pdf)) {
                PDFTextStripper stripper = new PDFTextStripper();
                String text = stripper.getText(doc);
                log.debug("Extracted text from NUMERIC PDF: {} chars", text.length());
                return text;
            }
        } else {
            // SCANNED -> OCR
            Path temp = Files.createTempDirectory("pdf_ocr_");
            try {
                List<Path> images = imageConverter.convertDocumentToImages(pdf, temp);
                String ocrText = ocrFromImages(images);
                log.debug("Extracted text from SCANNED PDF via OCR: {} chars", ocrText.length());
                return ocrText;
            } finally {
                // Cleanup temp dir
                Files.walk(temp).sorted((p1, p2) -> -p1.compareTo(p2)).forEach(p -> {
                    try { Files.delete(p); } catch (Exception e) { /* ignore */ }
                });
            }
        }
    }

    private String ocrFromImages(List<Path> images) throws TesseractException {
        if (images.isEmpty()) return "";
        ITesseract tesseract = new Tesseract();
        tesseract.setDatapath(tessdataPath);
        StringBuilder sb = new StringBuilder();
        for (Path img : images) {
            sb.append(tesseract.doOCR(img.toFile())).append("\n");
        }
        String result = sb.toString().trim();
        if (result.isEmpty()) {
            log.warn("OCR returned empty text for {} images", images.size());
        }
        return result;
    }
}