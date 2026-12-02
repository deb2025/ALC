package com.alcw.service;

/**
 * Verifies a Google ID token server-side and extracts verified user claims.
 */
public interface GoogleTokenVerifier {
    VerifiedGoogleUser verify(String idToken);

    record VerifiedGoogleUser(
            String subject,
            String email,
            boolean emailVerified,
            String name,
            String picture
    ) {}
}
