package bfi.pdfextractor.bfipdfextractor.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Domain value object representing a unique document identifier.
 * Pure domain concept - immutable and self-validating.
 */
public final class DocumentId {
    private final String value;

    private DocumentId(String value) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("DocumentId cannot be null or empty");
        }
        this.value = value.trim();
    }

    public static DocumentId of(String value) {
        return new DocumentId(value);
    }

    public static DocumentId generate() {
        return new DocumentId(UUID.randomUUID().toString());
    }

    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        DocumentId that = (DocumentId) obj;
        return Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return "DocumentId{" + value + "}";
    }
}
