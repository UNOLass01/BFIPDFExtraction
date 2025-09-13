package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import org.apache.log4j.Logger;
import java.io.*;
import java.util.ArrayList;
import java.util.List;

public class MixedContentFormatter {
    private static final Logger logger = Logger.getLogger(MixedContentFormatter.class);

    public static boolean formatMixedContent(String inputCsvPath, String outputCsvPath) {
        logger.info("Formatting mixed content CSV: " + inputCsvPath);
        try (BufferedReader reader = new BufferedReader(new FileReader(inputCsvPath));
             FileWriter writer = new FileWriter(outputCsvPath)) {

            boolean inTable = false;
            List<String> tableLines = new ArrayList<>();
            String line;

            while ((line = reader.readLine()) != null) {
                if (line.trim().startsWith("### PAGE")) continue;
                if (line.trim().equals("--- TABLE BEGIN ---")) {
                    inTable = true;
                    continue;
                }
                if (line.trim().equals("--- TABLE END ---")) {
                    inTable = false;
                    if (!tableLines.isEmpty()) {
                        writeFormattedTable(tableLines, writer);
                        tableLines.clear();
                    }
                    writer.write("\n");
                    continue;
                }
                if (inTable) {
                    if (!line.trim().isEmpty()) tableLines.add(line);
                } else if (!line.trim().isEmpty()) {
                    writer.write(line);
                    writer.write("\n");
                }
            }

            logger.info("Mixed content formatting completed: " + outputCsvPath);
            return true;
        } catch (IOException e) {
            logger.error("Error formatting mixed content: " + e.getMessage(), e);
            return false;
        }
    }

    private static void writeFormattedTable(List<String> tableLines, Writer writer) throws IOException {
        if (tableLines.isEmpty()) return;
        writer.write("--- TABLE BEGIN ---\n");
        List<List<String>> parsed = parseTableLines(tableLines);
        parsed = TableSanitizer.removeEmptyRowsAndColumns(parsed);  // Assumes TableSanitizer is available
        for (List<String> row : parsed) {
            writer.write(String.join(",", row.stream()
                    .map(TableSanitizer::escapeCell)
                    .toArray(String[]::new)));
            writer.write("\n");
        }
        writer.write("--- TABLE END ---\n");
    }

    private static List<List<String>> parseTableLines(List<String> tableLines) {
        List<List<String>> table = new ArrayList<>();
        for (String line : tableLines) table.add(parseCsvLine(line));
        int maxColumns = table.stream().mapToInt(List::size).max().orElse(0);
        table.forEach(row -> { while (row.size() < maxColumns) row.add(""); });
        return table;
    }

    private static List<String> parseCsvLine(String line) {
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