package com.supportcopilot.document;

import static org.assertj.core.api.Assertions.assertThat;

import com.supportcopilot.config.RagProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;

class DocumentChunkerTest {

    @Test
    void splitsLongTextIntoChunksWithCitationMetadata() {
        RagProperties properties = new RagProperties();
        properties.setChunkSize(60);
        properties.setChunkOverlap(10);
        properties.setMinChunkSizeChars(20);
        DocumentChunker chunker = new DocumentChunker(properties);

        String text = "Our support team answers every ticket within one business day. ".repeat(40);
        List<Document> chunks = chunker.chunk("acme", "doc-1", "faq.txt", List.of(new Document(text)));

        assertThat(chunks).hasSizeGreaterThan(1);
        for (int index = 0; index < chunks.size(); index++) {
            Document chunk = chunks.get(index);
            assertThat(chunk.getText()).isNotBlank();
            assertThat(chunk.getMetadata())
                    .containsEntry(DocumentChunker.METADATA_TENANT_ID, "acme")
                    .containsEntry(DocumentChunker.METADATA_DOCUMENT_ID, "doc-1")
                    .containsEntry(DocumentChunker.METADATA_FILE_NAME, "faq.txt")
                    .containsEntry(DocumentChunker.METADATA_CHUNK_INDEX, index)
                    .containsEntry(DocumentChunker.METADATA_TOTAL_CHUNKS, chunks.size());
        }
    }

    @Test
    void keepsShortTextAsOneChunk() {
        DocumentChunker chunker = new DocumentChunker(new RagProperties());

        List<Document> chunks = chunker.chunk(
                "acme", "doc-2", "short.txt", List.of(new Document("Refunds take 5 to 7 business days.")));

        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).getText()).isEqualTo("Refunds take 5 to 7 business days.");
        assertThat(chunks.get(0).getMetadata())
                .containsEntry(DocumentChunker.METADATA_CHUNK_INDEX, 0)
                .containsEntry(DocumentChunker.METADATA_TOTAL_CHUNKS, 1);
    }
}
