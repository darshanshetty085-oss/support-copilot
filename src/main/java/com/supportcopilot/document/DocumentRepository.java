package com.supportcopilot.document;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<DocumentEntity, String> {

    List<DocumentEntity> findAllByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<DocumentEntity> findByIdAndTenantId(String id, String tenantId);
}
