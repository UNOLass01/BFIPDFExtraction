package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableWriter;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableProcessor;
import bfi.pdfextractor.bfipdfextractor.application.ports.out.StoragePort;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TextBlockDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.stereotype.Component;
import technology.tabula.ObjectExtractor;
import technology.tabula.Page;
import technology.tabula.Table;
import technology.tabula.extractors.SpreadsheetExtractionAlgorithm;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class DocumentContentProcessor {
    private final TableWriter tableWriter;
    private final TableProcessor tableProcessor;
    private final StoragePort storage;

    private static final String TABLE_BEGIN_MARKER = "--- TABLE BEGIN ---";
    private static final String TABLE_END_MARKER = "--- TABLE END ---";
    private static final String PAGE_MARKER_PREFIX = "### PAGE";

    // Reads raw CSV from storage and writes formatted CSV to storage
    public boolean writeStructuredCsvData(Path inputCsv, Path outputCsv) {
        log.info("Processing structured content from: {}", inputCsv);
        try (InputStream in = storage.openRead(inputCsv);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
             OutputStream out = storage.openWrite(outputCsv);
             Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {

            boolean inTable = false;
            List<String> tableLines = new ArrayList<>();
            String line;

            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.startsWith(PAGE_MARKER_PREFIX)) {
                    // Preserve page markers to retain page numbers downstream
                    writer.write(trimmed);
                    writer.write("\n");
                    continue;
                }
                if (trimmed.equals(TABLE_BEGIN_MARKER)) {
                    inTable = true;
                    continue;
                }
                if (trimmed.equals(TABLE_END_MARKER)) {
                    inTable = false;
                    if (!tableLines.isEmpty()) {
                        writeStructuredTableData(tableLines, writer);
                        tableLines.clear();
                    }
                    writer.write("\n");
                    continue;
                }
                if (inTable) {
                    if (!trimmed.isEmpty()) tableLines.add(line);
                } else if (!trimmed.isEmpty()) {
                    writer.write(line);
                    writer.write("\n");
                }
            }

            log.info("Mixed content formatting completed: {}", outputCsv);
            return true;
        } catch (IOException e) {
            log.error("Error formatting mixed content: {}", e.getMessage(), e);
            return false;
        }
    }

    // Produces the raw CSV (mixed text + tables) and writes directly to storage
    public void extractMixedContentToCsv(File pdfFile, Path outputCsv) throws Exception {
        log.info("Extracting mixed content from PDF: {}", pdfFile.getAbsolutePath());
        try (PDDocument document = Loader.loadPDF(pdfFile);
             OutputStream out = storage.openWrite(outputCsv);
             Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {

            ObjectExtractor extractor = new ObjectExtractor(document);
            int pageCount = document.getNumberOfPages();
            SpreadsheetExtractionAlgorithm algo = new SpreadsheetExtractionAlgorithm();

            List<PagedTable> allTables = new ArrayList<>();
            List<PagedTextBlock> allTextBlocks = new ArrayList<>();

            // Extract tables and text blocks from each page
            for (int pageNum = 1; pageNum <= pageCount; pageNum++) {
                Page page = extractor.extract(pageNum);
                for (Table tabulaTable : algo.extract(page)) {
                    // Convert Tabula Table to DTO using mapper
                    TableDto tableDto = TabulaMapper.toTableDto(tabulaTable, pageNum);
                    if (tableProcessor.isValidTableStructure(tableDto)) {
                        allTables.add(new PagedTable(tableDto, pageNum));
                    }
                }

                PositionalTextStripper stripper = new PositionalTextStripper();
                stripper.setStartPage(pageNum);
                stripper.setEndPage(pageNum);
                stripper.getText(document);
                for (TextBlock domainBlock : stripper.getTextBlocks()) {
                    if (domainBlock.getText().trim().length() > 0) {
                        // Convert domain TextBlock to DTO using mapper
                        TextBlockDto blockDto = TabulaMapper.toTextBlockDto(domainBlock, pageNum);
                        allTextBlocks.add(new PagedTextBlock(blockDto, pageNum));
                    }
                }
            }

            List<List<PagedTable>> tableGroups = tableProcessor.groupMultiPageTableSequences(allTables);

            // Process each page and write mixed content to the provided writer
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
                            TableDto table = pt.getTable();
                            tableRegions.add(new TableRegion(table.getTop(), table.getBottom(),
                                    table.getLeft(), table.getRight()));
                        }
                    }
                }

                // Filter out text blocks that overlap with tables
                List<PagedTextBlock> nonOverlapping = new ArrayList<>();
                for (PagedTextBlock block : pageTextBlocks) {
                    boolean overlaps = false;
                    for (TableRegion r : tableRegions) {
                        // Create a temporary TextBlock for spatial overlap detection
                        TextBlockDto dto = block.getBlock();
                        TextBlock tempBlock = new TextBlock(dto.getText(), (float)dto.getX(), (float)dto.getY(),
                                                          (float)dto.getWidth(), (float)dto.getHeight());
                        if (tableProcessor.detectSpatialOverlap(tempBlock, r)) {
                            overlaps = true;
                            break;
                        }
                    }
                    if (!overlaps) nonOverlapping.add(block);
                }

                // Create content elements for sorting
                List<ContentElement> content = new ArrayList<>();
                for (PagedTextBlock b : nonOverlapping) {
                    content.add(new ContentElement(b.getBlock().getText(), (float)b.getBlock().getY(), ContentType.TEXT));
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
                StringWriter temp = new StringWriter(4096);

                for (ContentElement c : content) {
                    if (c.getType() == ContentType.TEXT) {
                        String t = c.getText().trim();
                        if (!t.isEmpty()) {
                            writer.append(DocumentTableProcessor.escapeCsvCellContent(t)).append("\n\n");
                        }
                    } else {
                        writer.append("--- TABLE BEGIN ---\n");
                        for (PagedTable pt : c.getTableGroup()) {
                            temp.getBuffer().setLength(0);
                            tableWriter.writeCSV(temp, pt.getTable());
                            writer.append(temp.toString()).append("\n");
                        }
                        writer.append("--- TABLE END ---\n\n");
                    }
                }
            }
            extractor.close();
        } catch (Exception e) {
            log.error("Error extracting mixed content: {}", e.getMessage(), e);
            throw e;
        }
    }

    // Helpers used by the class
    private void writeStructuredTableData(List<String> tableLines, Writer writer) throws IOException {
        if (tableLines.isEmpty()) return;
        writer.write("--- TABLE BEGIN ---\n");
        List<List<String>> parsed = writeStructuredTableData(tableLines);
        parsed = DocumentTableProcessor.removeEmptyRowsAndColumns(parsed);
        for (List<String> row : parsed) {
            writer.write(String.join(",", row.stream()
                    .map(DocumentTableProcessor::escapeCsvCellContent)
                    .toArray(String[]::new)));
            writer.write("\n");
        }
        writer.write("--- TABLE END ---\n");
    }

    private List<List<String>> writeStructuredTableData(List<String> tableLines) {
        List<List<String>> table = new ArrayList<>();
        for (String line : tableLines) table.add(parseCsvLine(line));
        int maxColumns = table.stream().mapToInt(List::size).max().orElse(0);
        table.forEach(row -> { while (row.size() < maxColumns) row.add(""); });
        return table;
    }

    private List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder currentCell = new StringBuilder();

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    currentCell.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                result.add(currentCell.toString().trim());
                currentCell = new StringBuilder();
            } else {
                currentCell.append(c);
            }
        }
        result.add(currentCell.toString().trim());
        return result;
    }
}