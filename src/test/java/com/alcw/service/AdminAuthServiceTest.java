package com.alcw.service;

import com.alcw.dto.AdminLoginRequest;
import com.alcw.dto.AdminLoginResponse;
import com.alcw.exception.AdminAccessDeniedException;
import com.alcw.exception.AdminAuthException;
import com.alcw.model.Admin;
import com.alcw.repository.AdminRepository;
import com.alcw.util.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminAuthServiceTest {

    private AdminRepository adminRepository;
    private PasswordEncoder passwordEncoder;
    private JwtUtil jwtUtil;
    private GoogleTokenVerifier googleTokenVerifier;

    @BeforeEach
    void setUp() {
        adminRepository = mock(AdminRepository.class);
        passwordEncoder = new BCryptPasswordEncoder(4);
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 900000L);
        ReflectionTestUtils.setField(jwtUtil, "issuer", "test-issuer");
        ReflectionTestUtils.invokeMethod(jwtUtil, "init");
        googleTokenVerifier = mock(GoogleTokenVerifier.class);
    }

    private AdminAuthService createService(String allowedEmails, String clientId, boolean legacyEnabled) {
        AdminAllowlistService allowlistService = new AdminAllowlistService(allowedEmails, adminRepository);
        return new AdminAuthService(
                adminRepository,
                passwordEncoder,
                jwtUtil,
                googleTokenVerifier,
                allowlistService,
                clientId,
                legacyEnabled
        );
    }

    @Test
    void googleLogin_allowsVerifiedAllowlistedEmail() {
        when(googleTokenVerifier.verify("valid-id-token")).thenReturn(
                new GoogleTokenVerifier.VerifiedGoogleUser("sub-1", "Admin@Example.com", true, "ALC Admin", "https://pic")
        );
        when(adminRepository.findByUsernameIgnoreCase("admin@example.com")).thenReturn(Optional.empty());

        AdminAuthService service = createService("admin@example.com, other@example.com", "client-123", true);
        AdminLoginResponse response = service.googleLogin("valid-id-token");

        assertNotNull(response.getToken());
        assertEquals("admin@example.com", response.getEmail());
        assertTrue(jwtUtil.validateAdminToken(response.getToken()));
        assertEquals("ADMIN", jwtUtil.extractAuthType(response.getToken()));
        assertNotNull(response.getExpiresAt());
    }

    @Test
    void googleLogin_rejectsUnverifiedEmail() {
        when(googleTokenVerifier.verify("unverified-token")).thenReturn(
                new GoogleTokenVerifier.VerifiedGoogleUser("sub-2", "admin@example.com", false, "ALC Admin", null)
        );

        AdminAuthService service = createService("admin@example.com", "client-123", true);

        AdminAccessDeniedException ex = assertThrows(
                AdminAccessDeniedException.class,
                () -> service.googleLogin("unverified-token")
        );
        assertTrue(ex.getMessage().toLowerCase().contains("verified"));
    }

    @Test
    void googleLogin_rejectsNonAllowlistedEmail() {
        when(googleTokenVerifier.verify("other-token")).thenReturn(
                new GoogleTokenVerifier.VerifiedGoogleUser("sub-3", "stranger@example.com", true, "Stranger", null)
        );

        AdminAuthService service = createService("admin@example.com", "client-123", true);

        AdminAccessDeniedException ex = assertThrows(
                AdminAccessDeniedException.class,
                () -> service.googleLogin("other-token")
        );
        assertTrue(ex.getMessage().toLowerCase().contains("not authorized"));
    }

    @Test
    void googleLogin_rejectsWhenAllowlistMissing() {
        AdminAuthService service = createService("", "client-123", true);
        assertThrows(IllegalStateException.class, () -> service.googleLogin("any-token"));
        verifyNoInteractions(googleTokenVerifier);
    }

    @Test
    void googleLogin_propagatesInvalidToken() {
        when(googleTokenVerifier.verify("bad-token")).thenThrow(new AdminAuthException("Invalid Google token"));

        AdminAuthService service = createService("admin@example.com", "client-123", true);
        assertThrows(AdminAuthException.class, () -> service.googleLogin("bad-token"));
    }

    @Test
    void legacyLogin_respectsFeatureFlag() {
        Admin admin = new Admin();
        admin.setUsername("legacy-admin");
        admin.setPassword(passwordEncoder.encode("secret123"));
        admin.setEnabled(true);
        when(adminRepository.findByUsername("legacy-admin")).thenReturn(Optional.of(admin));

        AdminLoginRequest req = new AdminLoginRequest();
        req.setUsername("legacy-admin");
        req.setPassword("secret123");

        AdminAuthService enabledService = createService("admin@example.com", "client-123", true);
        AdminLoginResponse response = enabledService.login(req);
        assertTrue(jwtUtil.validateAdminToken(response.getToken()));

        AdminAuthService disabledService = createService("admin@example.com", "client-123", false);
        assertThrows(AdminAccessDeniedException.class, () -> disabledService.login(req));
    }
}
