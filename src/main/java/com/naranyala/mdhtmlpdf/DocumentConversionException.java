package com.naranyala.mdhtmlpdf;

/** Raised when a document cannot be converted to the requested format. */
public class DocumentConversionException extends RuntimeException {
    public DocumentConversionException(String message, Throwable cause) {
        super(message, cause);
    }
}
