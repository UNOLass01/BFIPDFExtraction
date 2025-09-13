package bfi.pdfextractor.bfipdfextractor.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public class PdfProcessingException extends RuntimeException {
    public PdfProcessingException(String message) { super(message); }
}