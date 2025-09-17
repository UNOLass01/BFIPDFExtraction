package bfi.pdfextractor.bfipdfextractor.domain.model;

public class TableRegion {
    private final double top, bottom, left, right;

    public TableRegion(double top, double bottom, double left, double right) {
        this.top = top;
        this.bottom = bottom;
        this.left = left;
        this.right = right;
    }

    public double getBottom() {
        return bottom;
    }

    public double getLeft() {
        return left;
    }

    public double getRight() {
        return right;
    }

    public double getTop() {
        return top;
    }
}

