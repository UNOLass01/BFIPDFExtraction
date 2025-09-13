package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.apache.pdfbox.Loader;

import java.io.File;

@Component
@Slf4j
public class PDFClassifier implements DocumentClassifier {
    private static final int MAX_PAGES_TO_SAMPLE = 3;
    private static final int MIN_TEXT_CHARS_THRESHOLD = 50; // tune as needed

    @Override
    public PDFType classify(File pdf) throws Exception {
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            if (isTextRich(doc)) {
                log.debug("Classified PDF as NUMERIC");
                return PDFType.NUMERIC;
            }
            log.debug("Classified PDF as SCANNED");
            return PDFType.SCANNED;
        }
    }

    private boolean isTextRich(PDDocument doc) throws Exception {
        PDFTextStripper stripper = new PDFTextStripper();
        int pages = Math.min(doc.getNumberOfPages(), MAX_PAGES_TO_SAMPLE);
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= pages; i++) {
            stripper.setStartPage(i);
            stripper.setEndPage(i);
            sb.append(stripper.getText(doc));
            if (sb.length() >= MIN_TEXT_CHARS_THRESHOLD) return true;
        }
        String text = sb.toString().replaceAll("\\s+", "");
        boolean rich = text.length() >= MIN_TEXT_CHARS_THRESHOLD;
        log.debug("Text-rich classification: {} (length: {})", rich, text.length());
        return rich;
    }
}