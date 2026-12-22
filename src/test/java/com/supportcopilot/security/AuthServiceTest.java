package com.supportcopilot.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String SECRET = "test-secret-for-unit-tests-0123456789";

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        SecurityProperties properties = new SecurityProperties();
        properties.setJwtSecret(SECRET);
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtEncoder encoder = new NimbusJwtEncoder(new com.nimbusds.jose.jwk.source.ImmutableSecret<>(key));
        authService = new AuthService(userRepository, passwordEncoder, encoder, properties);
    }

    @Test
    void registersCustomerInCompanyTenantWithHashedPasswordAndSignedToken() {
        when(userRepository.existsByEmailIgnoreCase("darshan@acme.com")).thenReturn(false);

        AuthResponse response = authService.register(
                new RegisterRequest("Darshan@Acme.com", "secret123", "Darshan", "Acme Corp"));

        ArgumentCaptor<UserEntity> savedCaptor = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(savedCaptor.capture());
        UserEntity saved = savedCaptor.getValue();
        assertThat(saved.getTenantId()).isEqualTo("acme-corp");
        assertThat(saved.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(saved.getEmail()).isEqualTo("darshan@acme.com");
        assertThat(saved.getPasswordHash()).isNotEqualTo("secret123");
        assertThat(passwordEncoder.matches("secret123", saved.getPasswordHash())).isTrue();

        assertThat(response.tenantId()).isEqualTo("acme-corp");
        assertThat(response.role()).isEqualTo(UserRole.CUSTOMER);
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresAt()).isAfter(Instant.now());

        // The token can be verified by the decoder and carries the tenant and role claims.
        SecretKey key = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        var decoded = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256)
                .build()
                .decode(response.token());
        assertThat(decoded.getSubject()).isEqualTo("darshan@acme.com");
        assertThat(decoded.getClaimAsString("tenantId")).isEqualTo("acme-corp");
        assertThat(decoded.getClaimAsString("role")).isEqualTo("CUSTOMER");
    }

    @Test
    void rejectsDuplicateEmail() {
        when(userRepository.existsByEmailIgnoreCase("darshan@acme.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("darshan@acme.com", "secret123", "Darshan", "Acme")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already registered");
        verify(userRepository, never()).save(any());
    }

    @Test
    void logsInWithCorrectPasswordAndRejectsWrongPassword() {
        String hash = passwordEncoder.encode("secret123");
        UserEntity user = new UserEntity(
                "u-1", "darshan@acme.com", hash, "Darshan", "acme", UserRole.AGENT, Instant.now());
        when(userRepository.findByEmailIgnoreCase("darshan@acme.com")).thenReturn(Optional.of(user));

        AuthResponse response = authService.login(new LoginRequest("darshan@acme.com", "secret123"));
        assertThat(response.role()).isEqualTo(UserRole.AGENT);
        assertThat(response.token()).isNotBlank();

        assertThatThrownBy(() -> authService.login(new LoginRequest("darshan@acme.com", "wrong-password")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void rejectsUnknownEmailWithSameMessageAsWrongPassword() {
        when(userRepository.findByEmailIgnoreCase("nobody@acme.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody@acme.com", "secret123")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password.");
    }
}
