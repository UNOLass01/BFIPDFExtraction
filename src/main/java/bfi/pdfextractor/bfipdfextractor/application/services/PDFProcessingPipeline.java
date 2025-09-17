package bfi.pdfextractor.bfipdfextractor.application.services;

import bfi.pdfextractor.bfipdfextractor.adapters.out.pdf.DynamicTableWriter;
import bfi.pdfextractor.bfipdfextractor.adapters.out.pdf.MixedContentFormatter;
import bfi.pdfextractor.bfipdfextractor.adapters.out.pdf.TableSanitizer;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.DocumentClassifier;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TextExtractor;
import bfi.pdfextractor.bfipdfextractor.domain.model.*;
import bfi.pdfextractor.bfipdfextractor.adapters.out.pdf.TableUtility;
import bfi.pdfextractor.bfipdfextractor.domain.model.PagedTextBlock;
import org.apache.commons.lang3.StringEscapeUtils;
import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.log4j.Logger;
import org.springframework.stereotype.Service;
import technology.tabula.writers.CSVWriter;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PDFProcessingPipeline {
    private static final Logger logger = Logger.getLogger(PDFProcessingPipeline.class);

    private final DocumentClassifier classifier;
    private final TextExtractor textExtractor;

    public PDFProcessingPipeline(DocumentClassifier classifier, TextExtractor textExtractor) {
        this.classifier = classifier;
        this.textExtractor = textExtractor;
    }

    public Path execute(File pdf, Path outDir) throws Exception {
        DocumentClassifier.PDFType type = classifier.classify(pdf);

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path rawPath = outDir.resolve("raw_content_" + timestamp + ".csv");
        Path formattedPath = outDir.resolve("content_" + timestamp + ".csv");

        if (type == DocumentClassifier.PDFType.NUMERIC) {
            // 1) Extract raw mixed content (with page/table markers)
            extractMixedContent(pdf.getAbsolutePath(), rawPath.toString());

            // 2) Format the mixed content to a clean CSV
            boolean ok = MixedContentFormatter.formatMixedContent(rawPath.toString(), formattedPath.toString());
            if (ok) {
                try {
                    Files.deleteIfExists(rawPath);
                } catch (IOException e) {
                    logger.warn("Could not delete temp raw CSV: " + rawPath, e);
                }
                return formattedPath;
            } else {
                logger.warn("Formatting mixed content failed; returning raw CSV: " + rawPath);
                return rawPath;
            }
        } else {
            // SCANNED: Use OCR text (save as simple CSV-like with pages)
            String ocrText = textExtractor.extractText(pdf, type);
            try (FileWriter w = new FileWriter(formattedPath.toString())) {
                w.write(ocrText);
            }
            return formattedPath;
        }
    }

    /**
     * Main extraction logic: extracts tables and positional text, cleans tables, writes CSV
     */
    private static void extractMixedContent(String pdfPath, String outputCsvPath) throws Exception {
        logger.info("Extracting mixed content from PDF: " + pdfPath);
        try (PDDocument document = Loader.loadPDF(new File(pdfPath));
             FileWriter writer = new FileWriter(outputCsvPath)) {

            ObjectExtractor extractor = new ObjectExtractor(document);
            int pageCount = document.getNumberOfPages();
            SpreadsheetExtractionAlgorithm algo = new SpreadsheetExtractionAlgorithm();

            List<PagedTable> allTables = new ArrayList<>();
            List<PagedTextBlock> allTextBlocks = new ArrayList<>();

            // Extract tables and text blocks from each page
            for (int pageNum = 1; pageNum <= pageCount; pageNum++) {
                Page page = extractor.extract(pageNum);
                for (Table t : algo.extract(page)) {
                    if (TableUtility.isLikelyTable(t)) {
                        allTables.add(new PagedTable(t, pageNum));
                    }
                }

                PositionalTextStripper stripper = new PositionalTextStripper();
                stripper.setStartPage(pageNum);
                stripper.setEndPage(pageNum);
                stripper.getText(document);
                for (TextBlock b : stripper.getTextBlocks()) {
                    if (b.getText().trim().length() > 0) {
                        allTextBlocks.add(new PagedTextBlock(b, pageNum));
                    }
                }
            }

            List<List<PagedTable>> tableGroups = TableUtility.groupContinuousTables(allTables);

            // Process each page
            for (int pageNum = 1; pageNum <= pageCount; pageNum++) {
                writer.append("### PAGE ").append(String.valueOf(pageNum)).append(" ###\n");
                final int p = pageNum;

                List<PagedTextBlock> pageTextBlocks = new ArrayList<>();
                for (PagedTextBlock b : allTextBlocks) {
                    if (b.getPageNum() == p) pageTextBlocks.add(b);
                }

                List<TableRegion> tableRegions = new ArrayList<>();
                for (List<PagedTable> g : tableGroups) {
                    for (PagedTable pt : g) {
                        if (pt.getPageNum() == pageNum) {
                            tableRegions.add(new TableRegion(pt.getTable().getTop(), pt.getTable().getBottom(),
                                    pt.getTable().getLeft(), pt.getTable().getRight()));
                        }
                    }
                }

                // Filter out text blocks that overlap with tables
                List<PagedTextBlock> nonOverlapping = new ArrayList<>();
                for (PagedTextBlock block : pageTextBlocks) {
                    boolean overlaps = false;
                    for (TableRegion r : tableRegions) {
                        if (TableUtility.blocksOverlap(block.getBlock(), r)) {
                            overlaps = true;
                            break;
                        }
                    }
                    if (!overlaps) nonOverlapping.add(block);
                }

                // Create content elements for sorting
                List<ContentElement> content = new ArrayList<>();
                for (PagedTextBlock b : nonOverlapping) {
                    content.add(new ContentElement(b.getBlock().getText(), b.getBlock().getY(), ContentType.TEXT));
                }

                for (int gi = 0; gi < tableGroups.size(); gi++) {
                    List<PagedTable> group = tableGroups.get(gi);
                    PagedTable first = group.get(0);
                    if (first.getPageNum() == pageNum) {
                        content.add(new ContentElement(group, (float) first.getTable().getTop(),
                                ContentType.TABLE_GROUP, gi));
                    }
                }

                content.sort(Comparator.comparing(ContentElement::getY));

                // Write content to CSV
                DynamicTableWriter dtw = new DynamicTableWriter();
                StringWriter temp = new StringWriter(4096);

                for (ContentElement c : content) {
                    if (c.getType() == ContentType.TEXT) {
                        String t = c.getText().trim();
                        if (!t.isEmpty()) {

                            writer.append(DynamicTableWriter.escapeCsv(t)).append("\n\n");
                        }
                    } else {
                        writer.append("--- TABLE BEGIN ---\n");
                        for (PagedTable pt : c.getTableGroup()) {
                            temp.getBuffer().setLength(0);
                            dtw.write(temp, pt.getTable());
                            writer.append(temp.toString()).append("\n");
                        }
                        writer.append("--- TABLE END ---\n\n");
                    }
                }
            }
            extractor.close();
        } catch (Exception e) {
            logger.error("Error extracting mixed content: " + e.getMessage(), e);
        }

    }


}
