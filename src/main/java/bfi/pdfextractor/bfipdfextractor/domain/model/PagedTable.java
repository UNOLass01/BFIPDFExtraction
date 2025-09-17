package bfi.pdfextractor.bfipdfextractor.domain.model;

import technology.tabula.Table;

public class PagedTable {
    private Table table;
    private int pageNum;

    public PagedTable(Table table, int pageNum) {
        this.table = table;
        this.pageNum = pageNum;
    }

    public Table getTable() {
        return table;
    }

    public int getPageNum() {
        return pageNum;
    }
}