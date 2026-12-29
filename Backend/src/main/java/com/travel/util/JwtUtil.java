package com.travel.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    private static final int MIN_SECRET_BYTES = 32;
    private static final long EXPIRATION = 1000 * 60 * 60 * 10;

    private static volatile SecretKey secretKey;

    @Value("${JWT_SECRET:}")
    private String configuredSecret;

    @PostConstruct
    public void init() {
        String value = (configuredSecret != null && !configuredSecret.isBlank())
                ? configuredSecret
                : System.getenv("JWT_SECRET");

        if (value == null || value.isBlank()) {
            throw new IllegalStateException("JWT_SECRET environment variable must be set");
        }

        byte[] keyBytes = value.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least 32 bytes long");
        }

        secretKey = Keys.hmacShaKeyFor(keyBytes);
    }

    private static SecretKey getSecretKey() {
        if (secretKey == null) {
            throw new IllegalStateException("JWT_SECRET is not initialized");
        }
        return secretKey;
    }

    public static String generateToken(String email, String role) {
        return Jwts.builder()
                .setSubject(email)
                .claim("role", role)
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + EXPIRATION))
                .signWith(getSecretKey())
                .compact();
    }

    public static String extractEmail(String token) {
        try {
            return getClaims(token).getSubject();
        } catch (Exception e) {
            System.err.println("Error extracting email: " + e.getMessage());
            return null;
        }
    }

    
    public static String extractRole(String token) {
        try {
            String role = getClaims(token).get("role", String.class);
            return role != null ? role : "EMPLOYEE"; // DEFAULT ROLE
        } catch (Exception e) {
            System.err.println("Error extracting role: " + e.getMessage());
            return null;
        }
    }

    public static boolean validateToken(String token) {
        try {
            getClaims(token);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static Claims getClaims(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(getSecretKey())
                .build()
                .parseClaimsJws(token)
                .getBody();
    }
}
