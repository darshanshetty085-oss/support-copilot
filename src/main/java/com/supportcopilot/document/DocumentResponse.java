package com.supportcopilot.document;

import java.time.Instant;

public record DocumentResponse(
        String id,
        String fileName,
        String contentType,
        DocumentStatus status,
        int chunkCount,
        long sizeBytes,
        Instant createdAt,
        String failureReason) {

    public static DocumentResponse from(DocumentEntity entity) {
        return new DocumentResponse(
                entity.getId(),
                entity.getFileName(),
                entity.getContentType(),
                entity.getStatus(),
                entity.getChunkCount(),
                entity.getSizeBytes(),
                entity.getCreatedAt(),
                entity.getFailureReason());
    }
}
