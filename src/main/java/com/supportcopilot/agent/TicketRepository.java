package com.supportcopilot.agent;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketRepository extends JpaRepository<TicketEntity, String> {

    List<TicketEntity> findAllByTenantIdOrderByCreatedAtDesc(String tenantId);
}
