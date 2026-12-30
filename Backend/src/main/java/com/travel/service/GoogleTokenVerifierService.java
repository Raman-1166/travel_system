package com.travel.service;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;

@Service
public class GoogleTokenVerifierService {

    public record VerifiedGoogleUser(String email, String name) {}

    @Value("${GOOGLE_CLIENT_ID:}")
    private String configuredClientId;

    private GoogleIdTokenVerifier buildVerifier(String clientId) {
        return new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(),
                GsonFactory.getDefaultInstance()
        )
                .setAudience(Collections.singletonList(clientId))
                .build();
    }

    public VerifiedGoogleUser verify(String idTokenString) {
        String clientId = (configuredClientId != null && !configuredClientId.isBlank())
                ? configuredClientId.trim()
                : System.getenv("GOOGLE_CLIENT_ID");

        if (clientId == null || clientId.isBlank()) {
            throw new IllegalStateException("GOOGLE_CLIENT_ID environment variable must be set");
        }

        if (idTokenString == null || idTokenString.isBlank()) {
            throw new IllegalArgumentException("Google credential is required");
        }

        GoogleIdToken idToken;
        try {
            idToken = buildVerifier(clientId).verify(idTokenString.trim());
        } catch (GeneralSecurityException | IOException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid Google token");
        }

        if (idToken == null) {
            throw new IllegalArgumentException("Invalid Google token");
        }

        GoogleIdToken.Payload payload = idToken.getPayload();
        if (!Boolean.TRUE.equals(payload.getEmailVerified())) {
            throw new IllegalArgumentException("Google email is not verified");
        }

        String rawEmail = payload.getEmail();
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new IllegalArgumentException("Google email is missing");
        }
        String email = rawEmail.trim().toLowerCase(Locale.ROOT);

        Object nameClaim = payload.get("name");
        String name = (nameClaim instanceof String s && !s.isBlank())
                ? s.trim()
                : email.substring(0, email.indexOf('@') > 0 ? email.indexOf('@') : email.length());

        return new VerifiedGoogleUser(email, name);
    }
}
