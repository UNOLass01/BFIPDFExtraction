package bfi.pdfextractor.bfipdfextractor.domain.model.dto;

public final class TextBlockDto {
    private final String text;
    private final double x;
    private final double y;
    private final double width;
    private final double height;
    private final int page;

    public TextBlockDto(String text, double x, double y, double width, double height, int page) {
        this.text = text;
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.page = page;
    }

    public String getText() { return text; }
    public double getX() { return x; }
    public double getY() { return y; }
    public double getWidth() { return width; }
    public double getHeight() { return height; }
    public int getPage() { return page; }
}
