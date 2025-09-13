// File: src/main/java/bfi/pdfextractor/bfipdfextractor/adapters/out/pdf/DynamicTableWriter.java
package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.application.ports.out.TableWriter;
import bfi.pdfextractor.bfipdfextractor.domain.model.Table;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

@Component
@Primary
public class DynamicTableWriter implements TableWriter {
    private static final Logger log = LoggerFactory.getLogger(DynamicTableWriter.class);

    @Override
    public void writeCSV(List<Table> tables, Path outFile) throws IOException {
        if (outFile.getParent() != null) {
            Files.createDirectories(outFile.getParent());
        }
        try (BufferedWriter w = Files.newBufferedWriter(outFile, StandardCharsets.UTF_8)) {
            for (int ti = 0; ti < tables.size(); ti++) {
                Table t = tables.get(ti);
                // Write header
                List<String> header = t.getHeader() != null ? t.getHeader() : Collections.emptyList();
                writeLine(w, header);
                // Write rows
                if (t.getRows() != null) {
                    for (List<String> row : t.getRows()) {
                        writeLine(w, row != null ? row : Collections.emptyList());
                    }
                }
                if (ti < tables.size() - 1) {
                    w.write("\n"); // blank line between tables
                }
            }
        }
        log.info("Wrote {} tables to CSV: {}", tables.size(), outFile);
    }

    private void writeLine(BufferedWriter w, List<String> cells) throws IOException {
        for (int i = 0; i < cells.size(); i++) {
            String cell = cells.get(i);
            w.write(escapeCsv(cell));
            if (i < cells.size() - 1) w.write(',');
        }
        w.write('\n');
    }

    private String escapeCsv(String content) {
        if (content == null) return "";
        boolean hasSpecial = content.indexOf(',') >= 0 || content.indexOf('"') >= 0 || content.indexOf('\n') >= 0 || content.indexOf('\r') >= 0;
        if (hasSpecial) {
            return '"' + content.replace("\"", "\"\"") + '"';
        }
        return content;
    }

    // Write a Tabula table to an Appendable as CSV
    public void write(Appendable out, technology.tabula.Table table) throws IOException {
        for (java.util.List<technology.tabula.RectangularTextContainer> row : table.getRows()) {
            boolean first = true;
            for (technology.tabula.RectangularTextContainer cell : row) {
                if (!first) out.append(',');
                String text = cell != null ? cell.getText() : "";
                out.append(bfi.pdfextractor.bfipdfextractor.adapters.out.pdf.TableSanitizer.escapeCell(text));
                first = false;
            }
            out.append('\n');
        }
    }
}