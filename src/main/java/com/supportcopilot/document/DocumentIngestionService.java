package com.supportcopilot.document;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import com.supportcopilot.common.AppMetrics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

/**
 * Ingestion flow: validate file -> extract text (Tika) -> split into chunks -> embed and store
 * in Qdrant -> save document metadata in PostgreSQL.
 */
@Service
public class DocumentIngestionService {

    private static final Logger log = LoggerFactory.getLogger(DocumentIngestionService.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx", "txt", "md", "html", "htm");
    private static final int MAX_FAILURE_REASON_LENGTH = 1000;

    private final DocumentRepository repository;
    private final DocumentTextExtractor extractor;
    private final DocumentChunker chunker;
    private final VectorStore vectorStore;
    private final AppMetrics metrics;

    public DocumentIngestionService(
            DocumentRepository repository,
            DocumentTextExtractor extractor,
            DocumentChunker chunker,
            VectorStore vectorStore,
            AppMetrics metrics) {
        this.repository = repository;
        this.extractor = extractor;
        this.chunker = chunker;
        this.vectorStore = vectorStore;
        this.metrics = metrics;
    }

    public DocumentResponse ingest(MultipartFile file, String tenantId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File must not be empty.");
        }

        String fileName = StringUtils.cleanPath(
                Objects.requireNonNullElse(file.getOriginalFilename(), "document"));
        String extension = StringUtils.getFilenameExtension(fileName);
        if (extension == null || !ALLOWED_EXTENSIONS.contains(extension.toLowerCase(Locale.ROOT))) {
            throw new UnsupportedDocumentTypeException(fileName, extension == null ? "none" : extension);
        }

        String id = UUID.randomUUID().toString();
        String contentType = StringUtils.hasText(file.getContentType())
                ? file.getContentType()
                : "application/octet-stream";
        DocumentEntity entity = new DocumentEntity(
                id, tenantId, fileName, contentType, file.getSize(), Instant.now());
        repository.save(entity);

        try {
            List<Document> pages = extractor.extract(file.getResource());
            List<Document> chunks = chunker.chunk(tenantId, id, fileName, pages);
            if (chunks.isEmpty()) {
                throw new DocumentIngestionException("No readable text was found in " + fileName);
            }
            vectorStore.add(chunks);
            entity.markReady(chunks.size());
            repository.save(entity);
            metrics.documentIngested("ready");
            log.info("Ingested document {} ({}) as {} chunks", id, fileName, chunks.size());
            return DocumentResponse.from(entity);
        } catch (RuntimeException ex) {
            removeOrphanedChunks(id);
            entity.markFailed(truncate(
                    Objects.requireNonNullElse(ex.getMessage(), ex.getClass().getSimpleName())));
            repository.save(entity);
            metrics.documentIngested("failed");
            if (ex instanceof DocumentIngestionException ingestionException) {
                throw ingestionException;
            }
            throw new DocumentIngestionException("Could not ingest document " + fileName, ex);
        }
    }

    public List<DocumentResponse> list(String tenantId) {
        return repository.findAllByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(DocumentResponse::from)
                .toList();
    }

    public DocumentResponse get(String id, String tenantId) {
        return DocumentResponse.from(findEntity(id, tenantId));
    }

    public void delete(String id, String tenantId) {
        DocumentEntity entity = findEntity(id, tenantId);
        vectorStore.delete(DocumentChunker.METADATA_DOCUMENT_ID + " == '" + entity.getId() + "'");
        repository.delete(entity);
        log.info("Deleted document {} ({})", entity.getId(), entity.getFileName());
    }

    private DocumentEntity findEntity(String id, String tenantId) {
        return repository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    private void removeOrphanedChunks(String documentId) {
        try {
            vectorStore.delete(DocumentChunker.METADATA_DOCUMENT_ID + " == '" + documentId + "'");
        } catch (RuntimeException cleanupError) {
            log.warn("Could not remove chunks of failed document {}", documentId, cleanupError);
        }
    }

    private String truncate(String text) {
        return text.length() <= MAX_FAILURE_REASON_LENGTH
                ? text
                : text.substring(0, MAX_FAILURE_REASON_LENGTH);
    }
}
