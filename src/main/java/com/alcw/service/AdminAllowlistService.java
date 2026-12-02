package com.alcw.service;

import com.alcw.model.Admin;
import com.alcw.repository.AdminRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Resolves the server-side admin allowlist from environment configuration and database records.
 */
@Component
public class AdminAllowlistService {

    private final Set<String> allowedGoogleEmails;
    private final AdminRepository adminRepository;

    public AdminAllowlistService(
            @Value("${app.admin.allowed-emails:}") String allowedEmailsRaw,
            AdminRepository adminRepository
    ) {
        this.allowedGoogleEmails = Arrays.stream((allowedEmailsRaw == null ? "" : allowedEmailsRaw).split(","))
                .map(String::trim)
                .filter(email -> !email.isEmpty())
                .map(email -> email.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
        this.adminRepository = adminRepository;
    }

    public boolean isGoogleAllowlistConfigured() {
        return !allowedGoogleEmails.isEmpty();
    }

    public boolean isGoogleEmailAllowed(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (!allowedGoogleEmails.contains(normalized)) {
            return false;
        }
        // Respect explicit disable flag if a matching admin document exists in MongoDB
        Optional<Admin> dbAdmin = adminRepository.findByUsernameIgnoreCase(normalized);
        return dbAdmin.map(Admin::isEnabled).orElse(true);
    }

    public boolean isActiveAdminSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            return false;
        }
        String normalized = subject.trim().toLowerCase(Locale.ROOT);
        if (allowedGoogleEmails.contains(normalized)) {
            Optional<Admin> dbAdmin = adminRepository.findByUsernameIgnoreCase(normalized);
            return dbAdmin.map(Admin::isEnabled).orElse(true);
        }
        // Support legacy username-based admins while the legacy login flag is enabled
        return adminRepository.findByUsernameIgnoreCase(subject.trim())
                .map(Admin::isEnabled)
                .orElse(false);
    }
}
