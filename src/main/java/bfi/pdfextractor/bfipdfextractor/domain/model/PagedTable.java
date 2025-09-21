package bfi.pdfextractor.bfipdfextractor.domain.model;

import bfi.pdfextractor.bfipdfextractor.domain.model.dto.TableDto;

public class PagedTable {
    private TableDto table;
    private int pageNum;

    public PagedTable(TableDto table, int pageNum) {
        this.table = table;
        this.pageNum = pageNum;
    }

    public TableDto getTable() {
        return table;
    }

    public int getPageNum() {
        return pageNum;
    }
}