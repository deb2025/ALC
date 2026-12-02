package com.alcw.service;

import com.alcw.dto.AdminAuthConfigResponse;
import com.alcw.dto.AdminLoginRequest;
import com.alcw.dto.AdminLoginResponse;
import com.alcw.exception.AdminAccessDeniedException;
import com.alcw.exception.InvalidCredentialsException;
import com.alcw.model.Admin;
import com.alcw.repository.AdminRepository;
import com.alcw.util.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class AdminAuthService {
    private final AdminRepository adminRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final AdminAllowlistService adminAllowlistService;
    private final String googleClientId;
    private final boolean legacyLoginEnabled;

    public AdminAuthService(
            AdminRepository adminRepository,
            PasswordEncoder passwordEncoder,
            JwtUtil jwtUtil,
            GoogleTokenVerifier googleTokenVerifier,
            AdminAllowlistService adminAllowlistService,
            @Value("${app.admin.google.client-id:}") String googleClientId,
            @Value("${app.admin.legacy-login.enabled:true}") boolean legacyLoginEnabled
    ) {
        this.adminRepository = adminRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.googleTokenVerifier = googleTokenVerifier;
        this.adminAllowlistService = adminAllowlistService;
        this.googleClientId = googleClientId == null ? "" : googleClientId.trim();
        this.legacyLoginEnabled = legacyLoginEnabled;
    }

    public AdminAuthConfigResponse getAuthConfig() {
        return new AdminAuthConfigResponse(
                !googleClientId.isEmpty(),
                googleClientId,
                legacyLoginEnabled
        );
    }

    public AdminLoginResponse googleLogin(String idToken) {
        if (!adminAllowlistService.isGoogleAllowlistConfigured()) {
            throw new IllegalStateException("Admin Google allowlist (ADMIN_ALLOWED_EMAILS) is not configured on the server.");
        }

        GoogleTokenVerifier.VerifiedGoogleUser googleUser = googleTokenVerifier.verify(idToken);
        if (!googleUser.emailVerified()) {
            throw new AdminAccessDeniedException("Your Google account email must be verified before signing in as admin.");
        }

        String normalizedEmail = googleUser.email().trim().toLowerCase(Locale.ROOT);
        if (!adminAllowlistService.isGoogleEmailAllowed(normalizedEmail)) {
            throw new AdminAccessDeniedException("Access denied. This Google account is not authorized as an ALC admin.");
        }

        String token = jwtUtil.generateAdminToken(normalizedEmail);
        long expiresAt = System.currentTimeMillis() + jwtUtil.getExpirationMillis();
        return new AdminLoginResponse(
                "Admin signed in with Google",
                normalizedEmail,
                token,
                normalizedEmail,
                googleUser.name(),
                googleUser.picture(),
                expiresAt
        );
    }

    /**
     * Legacy username/password admin login kept behind app.admin.legacy-login.enabled for rollback safety.
     */
    public AdminLoginResponse login(AdminLoginRequest request) {
        if (!legacyLoginEnabled) {
            throw new AdminAccessDeniedException("Legacy username/password admin login is disabled. Please sign in with Google.");
        }
        String rawUsername = request.getUsername() == null ? "" : request.getUsername().trim();
        Admin admin = adminRepository.findByUsername(rawUsername)
                .or(() -> adminRepository.findByUsernameIgnoreCase(rawUsername))
                .orElseThrow(() -> new InvalidCredentialsException("Invalid credentials"));

        if (!admin.isEnabled()) {
            throw new InvalidCredentialsException("Admin not enabled. Contact ALC Admin Team");
        }

        if (!passwordEncoder.matches(request.getPassword(), admin.getPassword())) {
            throw new InvalidCredentialsException("Invalid credentials");
        }

        String token = jwtUtil.generateAdminToken(admin.getUsername());
        long expiresAt = System.currentTimeMillis() + jwtUtil.getExpirationMillis();
        return new AdminLoginResponse(
                "Admin Logged in",
                admin.getUsername(),
                token,
                admin.getUsername(),
                admin.getUsername(),
                null,
                expiresAt
        );
    }
}
