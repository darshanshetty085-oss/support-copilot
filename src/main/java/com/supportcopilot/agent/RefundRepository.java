package com.supportcopilot.agent;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<RefundRequestEntity, String> {

    Optional<RefundRequestEntity> findFirstByTenantIdAndOrderNumberAndStatus(
            String tenantId, String orderNumber, RefundStatus status);

    Optional<RefundRequestEntity> findByIdAndTenantId(String id, String tenantId);

    List<RefundRequestEntity> findAllByTenantIdOrderByCreatedAtDesc(String tenantId);
}
