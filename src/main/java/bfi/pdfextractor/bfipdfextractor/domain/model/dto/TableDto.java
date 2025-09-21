package bfi.pdfextractor.bfipdfextractor.domain.model.dto;

import java.util.List;

public final class TableDto {
    private final List<List<TableCellDto>> rows; // rectangular grid (empty strings allowed)
    private final double top;
    private final double bottom;
    private final double left;
    private final double right;
    private final int page;

    public TableDto(List<List<TableCellDto>> rows, double top, double bottom, double left, double right, int page) {
        this.rows = rows;
        this.top = top;
        this.bottom = bottom;
        this.left = left;
        this.right = right;
        this.page = page;
    }

    public List<List<TableCellDto>> getRows() { return rows; }
    public double getTop() { return top; }
    public double getBottom() { return bottom; }
    public double getLeft() { return left; }
    public double getRight() { return right; }
    public int getPage() { return page; }
}
