package com.supportcopilot.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.supportcopilot.common.AppMetrics;
import com.supportcopilot.config.RagProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class DocumentIngestionServiceTest {

    @Mock
    private DocumentRepository repository;

    @Mock
    private VectorStore vectorStore;

    private static final String TENANT_ID = "acme";

    @Captor
    private ArgumentCaptor<List<Document>> chunksCaptor;

    @Captor
    private ArgumentCaptor<DocumentEntity> entityCaptor;

    private SimpleMeterRegistry meterRegistry;
    private DocumentIngestionService service;

    @BeforeEach
    void setUp() {
        RagProperties properties = new RagProperties();
        properties.setChunkSize(60);
        properties.setChunkOverlap(10);
        properties.setMinChunkSizeChars(20);
        meterRegistry = new SimpleMeterRegistry();
        service = new DocumentIngestionService(
                repository,
                new DocumentTextExtractor(),
                new DocumentChunker(properties),
                vectorStore,
                new AppMetrics(meterRegistry));
        lenient().when(repository.save(any(DocumentEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void ingestsTextFileAndStoresChunksWithMetadata() {
        String text = "Customers can return items within 30 days of delivery. ".repeat(30);
        MockMultipartFile file = new MockMultipartFile(
                "file", "returns-policy.txt", "text/plain", text.getBytes(StandardCharsets.UTF_8));

        DocumentResponse response = service.ingest(file, TENANT_ID);

        assertThat(response.status()).isEqualTo(DocumentStatus.READY);
        assertThat(response.fileName()).isEqualTo("returns-policy.txt");
        assertThat(response.chunkCount()).isPositive();

        verify(vectorStore).add(chunksCaptor.capture());
        List<Document> chunks = chunksCaptor.getValue();
        assertThat(chunks).hasSize(response.chunkCount());
        assertThat(chunks.get(0).getText()).isNotBlank();
        assertThat(chunks.get(0).getMetadata())
                .containsEntry(DocumentChunker.METADATA_TENANT_ID, TENANT_ID)
                .containsEntry(DocumentChunker.METADATA_DOCUMENT_ID, response.id())
                .containsEntry(DocumentChunker.METADATA_FILE_NAME, "returns-policy.txt")
                .containsEntry(DocumentChunker.METADATA_CHUNK_INDEX, 0);
        verify(repository, times(2)).save(any(DocumentEntity.class));
        assertThat(meterRegistry.get(AppMetrics.DOCUMENTS_INGESTED).tag("outcome", "ready").counter().count())
                .isEqualTo(1.0);
    }

    @Test
    void rejectsUnsupportedFileExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "payload.exe", "application/octet-stream", "data".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.ingest(file, TENANT_ID))
                .isInstanceOf(UnsupportedDocumentTypeException.class)
                .hasMessageContaining("exe");
        verifyNoInteractions(repository, vectorStore);
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);

        assertThatThrownBy(() -> service.ingest(file, TENANT_ID))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(repository, vectorStore);
    }

    @Test
    void marksDocumentFailedAndCleansUpWhenVectorStoreFails() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "faq.txt", "text/plain", "Refunds take five days.".getBytes(StandardCharsets.UTF_8));
        doThrow(new RuntimeException("Qdrant is down")).when(vectorStore).add(any());

        assertThatThrownBy(() -> service.ingest(file, TENANT_ID))
                .isInstanceOf(DocumentIngestionException.class)
                .hasMessageContaining("faq.txt");

        verify(repository, times(2)).save(entityCaptor.capture());
        DocumentEntity saved = entityCaptor.getAllValues().get(1);
        assertThat(saved.getStatus()).isEqualTo(DocumentStatus.FAILED);
        assertThat(saved.getFailureReason()).contains("Qdrant is down");
        verify(vectorStore).delete("documentId == '" + saved.getId() + "'");
        assertThat(meterRegistry.get(AppMetrics.DOCUMENTS_INGESTED).tag("outcome", "failed").counter().count())
                .isEqualTo(1.0);
    }

    @Test
    void deletesVectorsBeforeMetadata() {
        String id = "11111111-1111-1111-1111-111111111111";
        DocumentEntity entity = new DocumentEntity(
                id, TENANT_ID, "faq.txt", "text/plain", 10, Instant.now());
        when(repository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.of(entity));

        service.delete(id, TENANT_ID);

        InOrder order = inOrder(vectorStore, repository);
        order.verify(vectorStore).delete("documentId == '" + id + "'");
        order.verify(repository).delete(entity);
    }

    @Test
    void doesNotFindDocumentOfAnotherTenant() {
        String id = "11111111-1111-1111-1111-111111111111";
        when(repository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id, TENANT_ID))
                .isInstanceOf(DocumentNotFoundException.class);
        verifyNoInteractions(vectorStore);
    }
}
