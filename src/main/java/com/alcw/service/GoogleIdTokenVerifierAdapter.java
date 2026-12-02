package com.alcw.service;

import com.alcw.exception.AdminAuthException;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

/**
 * Verifies Google Identity Services ID tokens using Google's public certificates and OAuth audience check.
 */
@Component
public class GoogleIdTokenVerifierAdapter implements GoogleTokenVerifier {

    private final String googleClientId;

    public GoogleIdTokenVerifierAdapter(@Value("${app.admin.google.client-id:}") String googleClientId) {
        this.googleClientId = googleClientId == null ? "" : googleClientId.trim();
    }

    @Override
    public VerifiedGoogleUser verify(String idToken) {
        if (googleClientId.isEmpty()) {
            throw new IllegalStateException("Google admin sign-in is not configured on the server.");
        }
        if (idToken == null || idToken.isBlank()) {
            throw new IllegalArgumentException("Google ID token is required.");
        }

        try {
            GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                    GoogleNetHttpTransport.newTrustedTransport(),
                    GsonFactory.getDefaultInstance()
            )
                    .setAudience(Collections.singletonList(googleClientId))
                    .build();

            GoogleIdToken verifiedToken = verifier.verify(idToken.trim());
            if (verifiedToken == null) {
                throw new AdminAuthException("Invalid or expired Google sign-in token. Please try again.");
            }

            GoogleIdToken.Payload payload = verifiedToken.getPayload();
            String email = payload.getEmail();
            if (email == null || email.isBlank()) {
                throw new AdminAuthException("Google account did not provide an email address.");
            }

            boolean emailVerified = Boolean.TRUE.equals(payload.getEmailVerified());
            String name = payload.get("name") != null ? String.valueOf(payload.get("name")) : email;
            String picture = payload.get("picture") != null ? String.valueOf(payload.get("picture")) : null;

            return new VerifiedGoogleUser(
                    payload.getSubject(),
                    email,
                    emailVerified,
                    name,
                    picture
            );
        } catch (AdminAuthException | IllegalArgumentException | IllegalStateException ex) {
            throw ex;
        } catch (GeneralSecurityException | IOException ex) {
            throw new IllegalStateException("Unable to verify Google sign-in token right now. Please try again.", ex);
        }
    }
}
