package com.supportcopilot.local;

import com.supportcopilot.agent.CreateOrderRequest;
import com.supportcopilot.agent.OrderEntity;
import com.supportcopilot.agent.OrderService;
import com.supportcopilot.agent.OrderStatus;
import com.supportcopilot.agent.RefundResponse;
import com.supportcopilot.agent.RefundService;
import com.supportcopilot.security.AuthService;
import com.supportcopilot.security.UserEntity;
import com.supportcopilot.security.UserRepository;
import com.supportcopilot.security.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds demo accounts and demo data for the local profile only.
 * It creates one ADMIN, one AGENT, one sample order and one PENDING refund request.
 * The real profile never runs this class. Data lives in the in-memory H2 database and is
 * lost when the app stops.
 */
@Component
@Profile("local")
@EnableConfigurationProperties(LocalSeedProperties.class)
public class LocalDemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LocalDemoDataSeeder.class);

    private static final String DEMO_ORDER_NUMBER = "ORD-1001";

    private final LocalSeedProperties properties;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final OrderService orderService;
    private final RefundService refundService;

    public LocalDemoDataSeeder(
            LocalSeedProperties properties,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            OrderService orderService,
            RefundService refundService) {
        this.properties = properties;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.orderService = orderService;
        this.refundService = refundService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.isEnabled()) {
            log.info("Local demo seed is disabled (app.local.seed.enabled=false).");
            return;
        }
        UserEntity admin = seedUser(
                properties.getAdminEmail(),
                properties.getAdminPassword(),
                properties.getAdminDisplayName(),
                properties.getAdminCompany(),
                UserRole.ADMIN);
        seedUser(
                properties.getAgentEmail(),
                properties.getAgentPassword(),
                properties.getAgentDisplayName(),
                properties.getAgentCompany(),
                UserRole.AGENT);
        if (admin != null) {
            seedDemoOrderAndRefund(admin.getTenantId());
        }
        log.info("Local demo login ADMIN: {} / {}", properties.getAdminEmail(), properties.getAdminPassword());
        log.info("Local demo login AGENT: {} / {}", properties.getAgentEmail(), properties.getAgentPassword());
    }

    private UserEntity seedUser(
            String email,
            String password,
            String displayName,
            String company,
            UserRole role) {
        if (email == null || email.isBlank()) {
            return null;
        }
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        Optional<UserEntity> existing = userRepository.findByEmailIgnoreCase(cleanEmail);
        if (existing.isPresent()) {
            return existing.get();
        }
        UserEntity user = new UserEntity(
                UUID.randomUUID().toString(),
                cleanEmail,
                passwordEncoder.encode(password),
                displayName.trim(),
                AuthService.toTenantId(company),
                role,
                Instant.now());
        userRepository.save(user);
        return user;
    }

    private void seedDemoOrderAndRefund(String tenantId) {
        if (orderService.findVisible(DEMO_ORDER_NUMBER, tenantId, null, true).isEmpty()) {
            orderService.create(
                    new CreateOrderRequest(
                            DEMO_ORDER_NUMBER,
                            properties.getDemoCustomerEmail(),
                            "Demo Wireless Headphones",
                            OrderStatus.DELIVERED,
                            new BigDecimal("129.99"),
                            "USD"),
                    tenantId);
        }
        Optional<OrderEntity> order = orderService.findVisible(DEMO_ORDER_NUMBER, tenantId, null, true);
        if (order.isPresent() && refundService.findPending(tenantId, DEMO_ORDER_NUMBER).isEmpty()) {
            RefundResponse refund = refundService.create(
                    order.get(), properties.getDemoCustomerEmail(), "Item arrived damaged");
            log.info("Local demo refund request {} created for order {} (PENDING).", refund.id(), DEMO_ORDER_NUMBER);
        }
    }
}
