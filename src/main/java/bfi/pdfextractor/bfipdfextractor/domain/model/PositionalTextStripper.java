package bfi.pdfextractor.bfipdfextractor.domain.model;


import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

import java.util.*;

public class PositionalTextStripper extends PDFTextStripper {
    private final List<TextBlock> textBlocks = new ArrayList<>();
    private final Map<Float, StringBuilder> lineBuilders = new HashMap<>();
    private final Map<Float, Float> lineWidths = new HashMap<>();
    private final Map<Float, Float> lineHeights = new HashMap<>();
    private final Map<Float, Float> lineXPositions = new HashMap<>();

    public PositionalTextStripper() throws java.io.IOException {
        super();
        setSortByPosition(true);
    }

    @Override
    protected void writeString(String text, List<TextPosition> textPositions) {
        if (textPositions.isEmpty()) return;

        for (TextPosition position : textPositions) {
            float y = position.getY();
            float height = position.getHeight();
            Float lineY = findLineY(y, height);

            if (lineY == null) {
                lineY = y;
                lineBuilders.put(lineY, new StringBuilder());
                lineWidths.put(lineY, 0f);
                lineHeights.put(lineY, height);
                lineXPositions.put(lineY, position.getX());
            }

            lineBuilders.get(lineY).append(position.getUnicode());
            float currentWidth = lineWidths.get(lineY);
            float newWidth = Math.max(currentWidth, position.getX() + position.getWidth() - lineXPositions.get(lineY));
            lineWidths.put(lineY, newWidth);
            float currentHeight = lineHeights.get(lineY);
            lineHeights.put(lineY, Math.max(currentHeight, height));
        }
    }

    private Float findLineY(float y, float height) {
        float threshold = height * 0.3f;
        for (Float existingY : lineBuilders.keySet()) {
            if (Math.abs(existingY - y) <= threshold) {
                return existingY;
            }
        }
        return null;
    }

    @Override
    protected void endDocument(org.apache.pdfbox.pdmodel.PDDocument document) throws java.io.IOException {
        for (Map.Entry<Float, StringBuilder> entry : lineBuilders.entrySet()) {
            Float y = entry.getKey();
            String lineText = entry.getValue().toString().trim();
            if (!lineText.isEmpty()) {
                float x = lineXPositions.get(y);
                float width = lineWidths.get(y);
                float height = lineHeights.get(y);
                textBlocks.add(new TextBlock(lineText, x, y - height, width, height));
            }
        }
        textBlocks.sort(Comparator.comparing(TextBlock::getY));
        super.endDocument(document);
    }

    public List<TextBlock> getTextBlocks() {
        return textBlocks;
    }
}