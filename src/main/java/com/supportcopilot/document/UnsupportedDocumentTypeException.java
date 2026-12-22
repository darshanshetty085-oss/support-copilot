package com.supportcopilot.document;

public class UnsupportedDocumentTypeException extends RuntimeException {

    public UnsupportedDocumentTypeException(String fileName, String extension) {
        super("Unsupported file type '" + extension + "' for file '" + fileName
                + "'. Allowed types: pdf, docx, txt, md, html, htm.");
    }
}
