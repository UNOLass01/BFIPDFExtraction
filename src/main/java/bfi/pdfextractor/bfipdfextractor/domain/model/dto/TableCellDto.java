package bfi.pdfextractor.bfipdfextractor.domain.model.dto;

public final class TableCellDto {
    private final String content;
    private final double left;
    private final double top;
    private final double width;
    private final double height;

    public TableCellDto(String content, double left, double top, double width, double height) {
        this.content = content;
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
    }

    public String getContent() { return content; }
    public double getLeft() { return left; }
    public double getTop() { return top; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
}
