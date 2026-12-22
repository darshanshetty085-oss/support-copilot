package com.supportcopilot.agent;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Human approval for refund requests. Security rules in SecurityConfig limit this controller
 * to the AGENT and ADMIN roles.
 */
@RestController
@RequestMapping("/api/refunds")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @GetMapping
    public List<RefundResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return refundService.list(jwt.getClaimAsString("tenantId"));
    }

    @PostMapping("/{id}/approve")
    public RefundResponse approve(
            @PathVariable String id,
            @Valid @RequestBody(required = false) RefundDecisionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return refundService.decide(id, jwt.getClaimAsString("tenantId"), jwt.getSubject(), true,
                request == null ? null : request.note());
    }

    @PostMapping("/{id}/reject")
    public RefundResponse reject(
            @PathVariable String id,
            @Valid @RequestBody(required = false) RefundDecisionRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return refundService.decide(id, jwt.getClaimAsString("tenantId"), jwt.getSubject(), false,
                request == null ? null : request.note());
    }
}
