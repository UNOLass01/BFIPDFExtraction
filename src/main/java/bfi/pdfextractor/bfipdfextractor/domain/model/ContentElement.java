package bfi.pdfextractor.bfipdfextractor.domain.model;

import java.util.List;

public class ContentElement {
    private final String text;
    private final List<PagedTable> tableGroup;
    private final float y;
    private  ContentType type;
    private final int groupIndex;

    public ContentElement(String text, float y, ContentType type) {
        this.text = text;
        this.y = y;
        this.type = type;
        this.groupIndex = 0;
        this.tableGroup = null;
    }

    public ContentElement(List<PagedTable> tableGroup, float y, ContentType type, int groupIndex) {
        this.tableGroup = tableGroup;
        this.y = y;
        this.type = type;
        this.groupIndex = groupIndex;
        this.text = null;
    }

    public ContentType getType() { return type; }
    public String getText() { return text; }
    public List<PagedTable> getTableGroup() { return tableGroup; }
    public float getY() { return y; }

    public int getGroupIndex() {
        return groupIndex;
    }
    public void setType(ContentType type) {
        this.type = type;
    }
}

