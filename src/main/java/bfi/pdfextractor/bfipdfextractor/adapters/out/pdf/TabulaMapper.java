package bfi.pdfextractor.bfipdfextractor.adapters.out.pdf;

import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableCellDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;
import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TextBlockDto;
import technology.tabula.RectangularTextContainer;
import technology.tabula.Table;
import bfi.pdfextractor.bfipdfextractor.domain.model.TextBlock;
import java.util.ArrayList;
import java.util.List;

/**
 * Adapter-side mapper: converts Tabula / positional text objects into DTOs used by ports/domain.
 * Keep this class in the adapter package so domain/model stays library-free.
 */
public final class TabulaMapper {

    private TabulaMapper() {}

    public static TableDto toTableDto(Table tabulaTable, int pageNum) {
        List<List<TableCellDto>> rows = new ArrayList<>();
        for (List<RectangularTextContainer> tr : tabulaTable.getRows()) {
            List<TableCellDto> row = new ArrayList<>();
            for (RectangularTextContainer cell : tr) {
                String text = cell == null || cell.getText() == null ? "" : cell.getText().replace("\r", "").replace("\n", " ").trim();
                double left = (cell == null) ? 0.0 : cell.getLeft();
                double top = (cell == null) ? 0.0 : cell.getTop();
                double width = (cell == null) ? 0.0 : cell.getWidth();
                double height = (cell == null) ? 0.0 : cell.getHeight();
                row.add(new TableCellDto(text, left, top, width, height));
            }
            rows.add(row);
        }
        return new TableDto(rows, tabulaTable.getTop(), tabulaTable.getBottom(),
                tabulaTable.getLeft(), tabulaTable.getRight(), pageNum);
    }

    public static TextBlockDto toTextBlockDto(TextBlock tb, int pageNum) {
        return new TextBlockDto(tb.getText(), tb.getX(), tb.getY(), tb.getWidth(), tb.getHeight(), pageNum);
    }
}
