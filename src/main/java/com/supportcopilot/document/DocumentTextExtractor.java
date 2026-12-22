package com.supportcopilot.document;

import java.util.List;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/**
 * Reads text from PDF, DOCX, HTML, Markdown and plain text files using Apache Tika.
 */
@Component
public class DocumentTextExtractor {

    public List<Document> extract(Resource resource) {
        List<Document> pages = new TikaDocumentReader(resource).read();
        return pages.stream()
                .filter(document -> document.getText() != null && !document.getText().isBlank())
                .toList();
    }
}
