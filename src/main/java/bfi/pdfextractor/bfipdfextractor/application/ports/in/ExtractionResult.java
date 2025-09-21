package bfi.pdfextractor.bfipdfextractor.application.ports.in;

import org.springframework.http.MediaType;

/**
 * Infrastructure result containing raw data for HTTP response.
 * Contains ONLY infrastructure concerns - NO business logic.
 */
public class ExtractionResult {
    private final byte[] data;
    private final String filename;
    private final MediaType mediaType;

    public ExtractionResult(byte[] data, String filename, MediaType mediaType) {
        this.data = data;
        this.filename = filename;
        this.mediaType = mediaType;
    }

    // Infrastructure getters only
    public byte[] getData() {
        return data;
    }

    public String getFilename() {
        return filename;
    }

    public MediaType getMediaType() {
        return mediaType;
    }

    // Infrastructure helper methods
    public boolean isEmpty() {
        return data == null || data.length == 0;
    }

    public long getSize() {
        return data != null ? data.length : 0;
    }
}
