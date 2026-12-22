package com.supportcopilot.document;

import com.supportcopilot.config.RagProperties;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.stereotype.Component;

/**
 * Splits extracted text into token-sized chunks and attaches citation metadata to each chunk.
 */
@Component
public class DocumentChunker {

    public static final String METADATA_TENANT_ID = "tenantId";
    public static final String METADATA_DOCUMENT_ID = "documentId";
    public static final String METADATA_FILE_NAME = "fileName";
    public static final String METADATA_CHUNK_INDEX = "chunkIndex";
    public static final String METADATA_TOTAL_CHUNKS = "totalChunks";

    private final TokenTextSplitter splitter;

    public DocumentChunker(RagProperties properties) {
        this.splitter = TokenTextSplitter.builder()
                .withChunkSize(properties.getChunkSize())
                .withChunkOverlap(properties.getChunkOverlap())
                .withMinChunkSizeChars(properties.getMinChunkSizeChars())
                .withKeepSeparator(true)
                .build();
    }

    public List<Document> chunk(String tenantId, String documentId, String fileName, List<Document> pages) {
        List<Document> pieces = splitter.apply(pages);
        int totalChunks = pieces.size();
        List<Document> chunks = new ArrayList<>(totalChunks);
        for (int index = 0; index < totalChunks; index++) {
            Document piece = pieces.get(index);
            Map<String, Object> metadata = new LinkedHashMap<>();
            metadata.put(METADATA_TENANT_ID, tenantId);
            metadata.put(METADATA_DOCUMENT_ID, documentId);
            metadata.put(METADATA_FILE_NAME, fileName);
            metadata.put(METADATA_CHUNK_INDEX, index);
            metadata.put(METADATA_TOTAL_CHUNKS, totalChunks);
            chunks.add(new Document(piece.getText(), metadata));
        }
        return chunks;
    }
}
