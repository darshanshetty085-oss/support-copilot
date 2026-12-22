package com.supportcopilot.agent;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Creates sample orders and finds the orders a user is allowed to see.
 */
@Service
public class OrderService {

    private final OrderRepository repository;

    public OrderService(OrderRepository repository) {
        this.repository = repository;
    }

    public OrderResponse create(CreateOrderRequest request, String tenantId) {
        String orderNumber = request.orderNumber().trim();
        if (repository.existsByTenantIdAndOrderNumber(tenantId, orderNumber)) {
            throw new IllegalArgumentException("Order " + orderNumber + " already exists.");
        }
        String currency = request.currency() == null || request.currency().isBlank()
                ? "USD"
                : request.currency().trim().toUpperCase(Locale.ROOT);
        if (!currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("currency must be a 3-letter code, for example USD.");
        }
        OrderEntity entity = new OrderEntity(
                UUID.randomUUID().toString(),
                tenantId,
                orderNumber,
                request.customerEmail().trim().toLowerCase(Locale.ROOT),
                request.itemName().trim(),
                request.status(),
                request.totalAmount(),
                currency,
                Instant.now());
        repository.save(entity);
        return OrderResponse.from(entity);
    }

    public List<OrderResponse> list(String tenantId) {
        return repository.findAllByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                .map(OrderResponse::from)
                .toList();
    }

    /**
     * Finds an order the user is allowed to see. Staff see every order of their company.
     * Customers see only their own orders. Another customer's order looks like a missing order,
     * so its details are not leaked.
     */
    public Optional<OrderEntity> findVisible(String orderNumber, String tenantId, String userEmail, boolean staff) {
        if (orderNumber == null || orderNumber.isBlank()) {
            return Optional.empty();
        }
        return repository.findByTenantIdAndOrderNumber(tenantId, orderNumber.trim())
                .filter(order -> staff || order.getCustomerEmail().equalsIgnoreCase(userEmail));
    }
}
