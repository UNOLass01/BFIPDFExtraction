package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;
import java.io.IOException;

public interface TableWriter {
    void writeCSV(Appendable writer, TableDto table) throws IOException;
}