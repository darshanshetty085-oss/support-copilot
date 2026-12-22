package com.supportcopilot.agent;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<OrderEntity, String> {

    Optional<OrderEntity> findByTenantIdAndOrderNumber(String tenantId, String orderNumber);

    boolean existsByTenantIdAndOrderNumber(String tenantId, String orderNumber);

    List<OrderEntity> findAllByTenantIdOrderByCreatedAtDesc(String tenantId);
}
