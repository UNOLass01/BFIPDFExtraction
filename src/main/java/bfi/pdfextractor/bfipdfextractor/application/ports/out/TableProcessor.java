package bfi.pdfextractor.bfipdfextractor.application.ports.out;

import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.PagedTable;
import bfi.pdfextractor.bfipdfextractor.domain.model.TableRegion;
import bfi.pdfextractor.bfipdfextractor.domain.model.TextBlock;

import java.util.List;

public interface TableProcessor {
    List<List<PagedTable>> groupMultiPageTableSequences(List<PagedTable> allTables);
    boolean isValidTableStructure(TableDto table);
    boolean detectSpatialOverlap(TextBlock block, TableRegion region);
}
