package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.ImageRenderer;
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
public class DocumentImageRenderer implements ImageRenderer {
    private static final float DEFAULT_DPI = 300f;
    private static final String IMAGE_FORMAT = "png";
    private static final String PAGE_FILE_PREFIX = "page_";
    private static final String IMAGE_FILE_EXTENSION = ".png";

    private final float renderingDpi;

    /**
     * Creates a document image renderer with default DPI (300)
     */
    public DocumentImageRenderer() {
        this(DEFAULT_DPI);
    }
    /**
     * Creates a document image renderer with specified DPI
     * @param  renderingDpi dots per inch for image rendering quality
     */
    public DocumentImageRenderer(float renderingDpi) {
        this.renderingDpi = renderingDpi;
        log.debug("Initialized DocumentImageRenderer with DPI: {}", renderingDpi);
    }

    @Override
    public List<Path> convertDocumentToImages(File pdf, Path tempDir) throws Exception {
        log.info("Converting PDF document to images: {} -> {}", pdf.getName(), tempDir);
        Files.createDirectories(tempDir);
        List<Path> outputs = new ArrayList<>();
        try (PDDocument doc = Loader.loadPDF(pdf)) {
            PDFRenderer renderer = new PDFRenderer(doc);
            for (int i = 0; i < doc.getNumberOfPages(); i++) {
                BufferedImage bim = renderer.renderImageWithDPI(i, DEFAULT_DPI, ImageType.RGB);
                Path out = tempDir.resolve(PAGE_FILE_PREFIX + (i + 1) + IMAGE_FILE_EXTENSION);
                ImageIO.write(bim, IMAGE_FORMAT, out.toFile());
                outputs.add(out);
                log.debug("Converted page {} to image: {}", i + 1, out.getFileName());
            }
        }
        log.info("Converted {} pages to images in {}", outputs.size(), tempDir);
        return outputs;
    }
}