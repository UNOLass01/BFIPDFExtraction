package bfi.pdfextractor.bfipdfextractor.domain.model;

import java.util.List;

/**
 * Domain value object representing a block of content extracted from a document.
 * Pure domain concept - can be text or tabular data.
 */
public abstract class ContentBlock {
    private final int pageNumber;
    private final String content;

    protected ContentBlock(String content, int pageNumber) {
        this.content = content;
        this.pageNumber = pageNumber;
    }

    public String getContent() {
        return content;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public abstract ContentType getType();

    /**
     * Check if this content block contains table data
     */
    public boolean hasTableData() {
        return this instanceof TableContent;
    }

    /**
     * Get table data if this is a table content block
     */
    public List<List<String>> getTableData() {
        if (this instanceof TableContent) {
            return ((TableContent) this).getTableDataRows();
        }
        throw new UnsupportedOperationException("This content block does not contain table data");
    }

    /**
     * Text content block - represents plain text extracted from document
     */
    public static class TextContent extends ContentBlock {
        public TextContent(String content, int pageNumber) {
            super(content, pageNumber);
        }

        @Override
        public ContentType getType() {
            return ContentType.TEXT;
        }
    }

    /**
     * Table content block - represents structured tabular data
     */
    public static class TableContent extends ContentBlock {
        private final int rowCount;
        private final int columnCount;
        private final List<List<String>> tableDataRows;

        public TableContent(String content, int pageNumber, int rowCount, int columnCount, List<List<String>> tableDataRows) {
            super(content, pageNumber);
            this.rowCount = rowCount;
            this.columnCount = columnCount;
            this.tableDataRows = tableDataRows;
        }

        @Override
        public ContentType getType() {
            return ContentType.TABLE;
        }

        public int getRowCount() {
            return rowCount;
        }

        public int getColumnCount() {
            return columnCount;
        }

        public List<List<String>> getTableDataRows() {
            return tableDataRows;
        }

        public boolean hasValidStructure() {
            return rowCount > 0 && columnCount > 0;
        }
    }

    public enum ContentType {
        TEXT, TABLE
    }
}
