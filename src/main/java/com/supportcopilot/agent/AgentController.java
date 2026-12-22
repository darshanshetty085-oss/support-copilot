package com.supportcopilot.agent;

import com.supportcopilot.security.UserRole;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agent")
public class AgentController {

    private final SupportAgentService supportAgentService;

    public AgentController(SupportAgentService supportAgentService) {
        this.supportAgentService = supportAgentService;
    }

    @PostMapping("/chat")
    public AgentResponse chat(@Valid @RequestBody AgentRequest request, @AuthenticationPrincipal Jwt jwt) {
        String userId = jwt.getClaimAsString("userId");
        if (userId == null || userId.isBlank()) {
            userId = jwt.getSubject();
        }
        return supportAgentService.chat(
                request, jwt.getClaimAsString("tenantId"), userId, jwt.getSubject(), role(jwt));
    }

    private static UserRole role(Jwt jwt) {
        String role = jwt.getClaimAsString("role");
        if (role == null) {
            return UserRole.CUSTOMER;
        }
        try {
            return UserRole.valueOf(role);
        } catch (IllegalArgumentException ex) {
            return UserRole.CUSTOMER;
        }
    }
}
