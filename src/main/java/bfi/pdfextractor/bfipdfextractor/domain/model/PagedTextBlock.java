package bfi.pdfextractor.bfipdfextractor.domain.model;

import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TextBlockDto;

public class PagedTextBlock {
    private TextBlockDto block;
    private int pageNum;

    public PagedTextBlock(TextBlockDto block, int pageNum) {
        this.block = block;
        this.pageNum = pageNum;
    }

    public TextBlockDto getBlock() {
        return block;
    }

    public int getPageNum() {
        return pageNum;
    }
}
