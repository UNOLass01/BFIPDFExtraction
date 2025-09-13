package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.ImageConverter;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Component
@Slf4j
public class PDFToImageConverter implements ImageConverter {
    private final float dpi;

    public PDFToImageConverter() { this(300f); }
    public PDFToImageConverter(float dpi) { this.dpi = dpi; }

    @Override
    public List<Path> toImages(File pdf, Path tempDir) throws Exception {
        Files.createDirectories(tempDir);
        List<Path> outputs = new ArrayList<>();
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            for (int i = 0; i < doc.getNumberOfPages(); i++) {
                BufferedImage bim = renderer.renderImageWithDPI(i, dpi, ImageType.RGB);
                Path out = tempDir.resolve("page_" + (i + 1) + ".png");
                ImageIO.write(bim, "png", out.toFile());
                outputs.add(out);
                log.debug("Converted page {} to image: {}", i + 1, out.getFileName());
            }
        }
        log.info("Converted {} pages to images in {}", outputs.size(), tempDir);
        return outputs;
    }
}