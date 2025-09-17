package bfi.pdfextractor.bfipdfextractor.domain.model;

public class PagedTextBlock {
    private TextBlock block;
    private int pageNum;

    public PagedTextBlock(TextBlock block, int pageNum) {
        this.block = block;
        this.pageNum = pageNum;
    }

    public TextBlock getBlock() {
        return block;
    }

    public int getPageNum() {
        return pageNum;
    }
}
