package com.alcw.controller;

import com.alcw.dto.AdminAuthConfigResponse;
import com.alcw.dto.AdminGoogleLoginRequest;
import com.alcw.dto.AdminLoginRequest;
import com.alcw.dto.AdminLoginResponse;
import com.alcw.service.AdminAuthService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final AdminAuthService adminAuthService;

    public AdminController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @GetMapping("/auth-config")
    public ResponseEntity<AdminAuthConfigResponse> getAuthConfig() {
        return ResponseEntity.ok(adminAuthService.getAuthConfig());
    }

    @PostMapping("/google-login")
    public ResponseEntity<AdminLoginResponse> googleLogin(@RequestBody AdminGoogleLoginRequest request) {
        String idToken = request != null ? request.getIdToken() : null;
        return ResponseEntity.ok(adminAuthService.googleLogin(idToken));
    }

    // Legacy admin login (controlled by app.admin.legacy-login.enabled)
    @PostMapping("/login")
    public ResponseEntity<AdminLoginResponse> login(@RequestBody AdminLoginRequest request) {
        return ResponseEntity.ok(adminAuthService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(Authentication authentication) {
        String username = authentication != null ? authentication.getName() : "";
        return ResponseEntity.ok(Map.of(
                "authenticated", true,
                "email", username,
                "role", "ROLE_ADMIN"
        ));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout() {
        return ResponseEntity.ok(Map.of("message", "Admin logged out successfully"));
    }
}
