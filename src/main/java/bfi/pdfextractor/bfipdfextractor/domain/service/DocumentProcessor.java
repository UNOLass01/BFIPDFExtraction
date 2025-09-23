package bfi.pdfextractor.bfipdfextractor.domain.service;

import bfi.pdfextractor.bfipdfextractor.domain.model.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Domain service that orchestrates document processing operations.
 * Coordinates content classification and domain object creation.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class DocumentProcessor {

    private final ContentClassifier contentClassifier;

    private static final String TABLE_BEGIN_MARKER = "--- TABLE BEGIN ---";
    private static final String TABLE_END_MARKER = "--- TABLE END ---";
    private static final String PAGE_MARKER_PREFIX = "### PAGE";

    /**
     * Main orchestration method - processes raw extraction results into clean domain model.
     * This is the key method that provides architectural value.
     */
    public DocumentExtractionResult processExtractionResult(String rawContent,
                                                           String algorithm,
                                                           String originalFilename,
                                                           Instant startTime) {

        // 1. Classify document type using domain logic
        DocumentType documentType = contentClassifier.classifyDocumentType(rawContent, algorithm);

        // 2. Create content blocks based on classification
        List<ContentBlock> contentBlocks = createContentBlocks(rawContent, documentType);

        // 3. Create processing metadata
        ProcessingMetadata metadata = createProcessingMetadata(startTime, algorithm);

        log.debug("Processed document: type={}, blocks={}", documentType, contentBlocks.size());

        return new DocumentExtractionResult(documentType, contentBlocks, 1, metadata);
    }

    private List<ContentBlock> createContentBlocks(String content, DocumentType documentType) {
        List<ContentBlock> blocks = new ArrayList<>();

        if (content == null || content.trim().isEmpty()) {
            return blocks;
        }

        if (documentType == DocumentType.SCANNED) {
            blocks.add(new ContentBlock.TextContent(content.trim(), 1));
        } else if (contentClassifier.isTabularContent(content)) {
            // Parse content to extract only tables between markers
            blocks.addAll(parseStructuredContent(content));
        } else {
            blocks.add(new ContentBlock.TextContent(content.trim(), 1));
        }

        return blocks;
    }

    /**
     * Parses content to extract tables only from content between --- TABLE BEGIN --- and --- TABLE END --- markers
     */
    private List<ContentBlock> parseStructuredContent(String content) {
        List<ContentBlock> blocks = new ArrayList<>();
        String[] lines = content.split("\n");

        boolean inTable = false;
        List<String> tableLines = new ArrayList<>();
        List<String> textLines = new ArrayList<>();
        int currentPageNumber = 1;
        int tableIndex = 0;

        for (String line : lines) {
            String trimmedLine = line.trim();

            // Track page numbers
            if (trimmedLine.startsWith(PAGE_MARKER_PREFIX)) {
                try {
                    String pageStr = trimmedLine.replace(PAGE_MARKER_PREFIX, "").replaceAll("[^0-9]", "");
                    if (!pageStr.isEmpty()) {
                        currentPageNumber = Integer.parseInt(pageStr);
                    }
                } catch (NumberFormatException e) {
                    // Keep current page number if parsing fails
                }
                continue;
            }

            if (trimmedLine.equals(TABLE_BEGIN_MARKER)) {
                // Save any accumulated text before starting table
                if (!textLines.isEmpty()) {
                    String textContent = String.join("\n", textLines).trim();
                    if (!textContent.isEmpty()) {
                        blocks.add(new ContentBlock.TextContent(textContent, currentPageNumber));
                    }
                    textLines.clear();
                }
                inTable = true;
                continue;
            }

            if (trimmedLine.equals(TABLE_END_MARKER)) {
                // Process accumulated table lines as a table
                if (!tableLines.isEmpty()) {
                    List<List<String>> tableData = parseTableLines(tableLines);
                    if (!tableData.isEmpty()) {
                        int rowCount = tableData.size();
                        int columnCount = tableData.get(0).size();
                        String tableContent = String.join("\n", tableLines);

                        blocks.add(new ContentBlock.TableContent(
                            tableContent, currentPageNumber, rowCount, columnCount, tableData));

                        log.debug("Extracted table {} from page {} with {} rows and {} columns",
                                tableIndex++, currentPageNumber, rowCount, columnCount);
                    }
                    tableLines.clear();
                }
                inTable = false;
                continue;
            }

            if (inTable) {
                if (!trimmedLine.isEmpty()) {
                    tableLines.add(line);
                }
            } else {
                if (!trimmedLine.isEmpty()) {
                    textLines.add(line);
                }
            }
        }

        // Handle any remaining text at the end
        if (!textLines.isEmpty()) {
            String textContent = String.join("\n", textLines).trim();
            if (!textContent.isEmpty()) {
                blocks.add(new ContentBlock.TextContent(textContent, currentPageNumber));
            }
        }

        log.debug("Parsed structured content: extracted {} content blocks ({} tables)",
                blocks.size(), blocks.stream().mapToInt(b -> b.getType() == ContentBlock.ContentType.TABLE ? 1 : 0).sum());

        return blocks;
    }

    /**
     * Parses table lines into a structured 2D list
     */
    private List<List<String>> parseTableLines(List<String> tableLines) {
        List<List<String>> tableData = new ArrayList<>();

        if (tableLines.isEmpty()) {
            return tableData;
        }

        // First pass: determine maximum column count
        int maxColumns = 0;
        for (String line : tableLines) {
            List<String> parsedRow = parseCsvLine(line);
            maxColumns = Math.max(maxColumns, parsedRow.size());
        }

        // Second pass: parse all rows and normalize column count
        for (String line : tableLines) {
            List<String> parsedRow = parseCsvLine(line);

            // Pad row to match max columns
            while (parsedRow.size() < maxColumns) {
                parsedRow.add("");
            }

            tableData.add(parsedRow);
        }

        return tableData;
    }

    /**
     * Parses a single CSV line handling quoted values and escaped characters
     */
    private List<String> parseCsvLine(String csvLine) {
        List<String> cells = new ArrayList<>();
        boolean isInsideQuotes = false;
        StringBuilder currentCell = new StringBuilder();

        for (int i = 0; i < csvLine.length(); i++) {
            char currentChar = csvLine.charAt(i);

            if (currentChar == '"') {
                if (isInsideQuotes && i + 1 < csvLine.length() && csvLine.charAt(i + 1) == '"') {
                    // Handle escaped quote
                    currentCell.append('"');
                    i++; // Skip next quote
                } else {
                    isInsideQuotes = !isInsideQuotes;
                }
            } else if (currentChar == ',' && !isInsideQuotes) {
                cells.add(currentCell.toString().trim());
                currentCell = new StringBuilder();
            } else {
                currentCell.append(currentChar);
            }
        }

        cells.add(currentCell.toString().trim());
        return cells;
    }

    private ProcessingMetadata createProcessingMetadata(Instant startTime, String algorithm) {
        Duration processingTime = Duration.between(startTime, Instant.now());
        DocumentId documentId = DocumentId.generate();

        return new ProcessingMetadata(startTime, processingTime, algorithm, documentId.getValue());
    }

    private int estimateColumnCount(String[] lines) {
        if (lines.length == 0) return 0;

        int maxColumns = 0;
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            int columns = line.split(",").length;
            maxColumns = Math.max(maxColumns, columns);
        }

        return maxColumns;
    }

    private List<List<String>> parseContentToTableData(String[] lines, int columnCount) {
        List<List<String>> tableData = new ArrayList<>();

        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            String[] columns = line.split(",");
            List<String> rowData = new ArrayList<>();

            for (int i = 0; i < columnCount; i++) {
                if (i < columns.length) {
                    rowData.add(columns[i].trim());
                } else {
                    rowData.add(""); // Add empty string for missing columns
                }
            }

            tableData.add(rowData);
        }

        return tableData;
    }
}
