package com.supportcopilot.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.supportcopilot.common.AppMetrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RefundServiceTest {

    private static final String TENANT_ID = "acme";
    private static final String REFUND_ID = "44444444-4444-4444-4444-444444444444";

    @Mock
    private RefundRepository repository;

    private SimpleMeterRegistry meterRegistry;
    private RefundService service;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        service = new RefundService(repository, new AppMetrics(meterRegistry));
    }

    private RefundRequestEntity pendingRefund() {
        return new RefundRequestEntity(
                REFUND_ID,
                TENANT_ID,
                "ORD-1001",
                "darshan@example.com",
                "Broken on arrival",
                new BigDecimal("129.99"),
                "USD",
                Instant.now());
    }

    @Test
    void createsPendingRequestFromOrder() {
        OrderEntity order = new OrderEntity(
                "33333333-3333-3333-3333-333333333333",
                TENANT_ID,
                "ORD-1001",
                "darshan@example.com",
                "Wireless Headphones",
                OrderStatus.DELIVERED,
                new BigDecimal("129.99"),
                "USD",
                Instant.now());

        RefundResponse response = service.create(order, "darshan@example.com", "  ");

        assertThat(response.status()).isEqualTo(RefundStatus.PENDING);
        assertThat(response.orderNumber()).isEqualTo("ORD-1001");
        assertThat(response.amount()).isEqualByComparingTo("129.99");
        assertThat(response.reason()).isEqualTo("Customer requested a refund");
        verify(repository).save(any(RefundRequestEntity.class));
    }

    @Test
    void approveMovesPendingRequestToApproved() {
        RefundRequestEntity entity = pendingRefund();
        when(repository.findByIdAndTenantId(REFUND_ID, TENANT_ID)).thenReturn(Optional.of(entity));

        RefundResponse response = service.decide(REFUND_ID, TENANT_ID, "agent@acme.com", true, "Approved per policy");

        assertThat(response.status()).isEqualTo(RefundStatus.APPROVED);
        assertThat(response.decidedBy()).isEqualTo("agent@acme.com");
        assertThat(response.decisionNote()).isEqualTo("Approved per policy");
        assertThat(response.decidedAt()).isNotNull();
        verify(repository).save(entity);
        assertThat(meterRegistry.get(AppMetrics.REFUND_DECISIONS).tag("decision", "approved").counter().count())
                .isEqualTo(1.0);
    }

    @Test
    void rejectMovesPendingRequestToRejected() {
        RefundRequestEntity entity = pendingRefund();
        when(repository.findByIdAndTenantId(REFUND_ID, TENANT_ID)).thenReturn(Optional.of(entity));

        RefundResponse response = service.decide(REFUND_ID, TENANT_ID, "agent@acme.com", false, null);

        assertThat(response.status()).isEqualTo(RefundStatus.REJECTED);
        assertThat(response.decisionNote()).isNull();
        assertThat(meterRegistry.get(AppMetrics.REFUND_DECISIONS).tag("decision", "rejected").counter().count())
                .isEqualTo(1.0);
    }

    @Test
    void cannotDecideTheSameRequestTwice() {
        RefundRequestEntity entity = pendingRefund();
        entity.approve("agent@acme.com", "ok", Instant.now());
        when(repository.findByIdAndTenantId(REFUND_ID, TENANT_ID)).thenReturn(Optional.of(entity));

        assertThatThrownBy(() -> service.decide(REFUND_ID, TENANT_ID, "other@acme.com", false, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already APPROVED");
    }

    @Test
    void cannotFindRefundOfAnotherTenant() {
        when(repository.findByIdAndTenantId(REFUND_ID, "other")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.decide(REFUND_ID, "other", "agent@other.com", true, null))
                .isInstanceOf(RefundNotFoundException.class);
    }
}
