package com.college.productmanagement.security;

import com.college.productmanagement.config.AuthenticatedUser;
import com.college.productmanagement.entity.User;
import com.college.productmanagement.entity.enums.RoleName;
import com.college.productmanagement.exception.UnauthorizedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;

/**
 * Lightweight stateless HMAC-SHA256 bearer token service.
 * Token format: base64url(userId|email|role|expiresAtEpochSeconds).base64url(hmacSha256Signature)
 */
@Service
public class TokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final byte[] secretKeyBytes;
    private final long expirationSeconds;

    public TokenService(
            @Value("${app.security.token-secret}") String secret,
            @Value("${app.security.token-expiration-minutes:1440}") long expirationMinutes
    ) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("app.security.token-secret must not be blank");
        }
        this.secretKeyBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = expirationMinutes * 60L;
    }

    public String generateToken(User user) {
        long expiresAt = Instant.now().getEpochSecond() + expirationSeconds;
        String payload = user.getId() + "|"
                + user.getEmail() + "|"
                + user.getRole().getName().name() + "|"
                + expiresAt;
        String encodedPayload = URL_ENCODER.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String encodedSignature = URL_ENCODER.encodeToString(sign(encodedPayload));
        return encodedPayload + "." + encodedSignature;
    }

    public AuthenticatedUser validateAndParseToken(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Authentication token is missing");
        }
        String[] segments = token.split("\\.");
        if (segments.length != 2) {
            throw new UnauthorizedException("Invalid authentication token format");
        }

        String encodedPayload = segments[0];
        String encodedSignature = segments[1];

        byte[] expectedSignature = sign(encodedPayload);
        byte[] actualSignature;
        try {
            actualSignature = URL_DECODER.decode(encodedSignature);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid token signature encoding");
        }

        if (!MessageDigest.isEqual(expectedSignature, actualSignature)) {
            throw new UnauthorizedException("Invalid authentication token signature");
        }

        String payload;
        try {
            payload = new String(URL_DECODER.decode(encodedPayload), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid token payload encoding");
        }

        String[] fields = payload.split("\\|");
        if (fields.length != 4) {
            throw new UnauthorizedException("Malformed authentication token payload");
        }

        try {
            Long userId = Long.parseLong(fields[0]);
            String email = fields[1];
            RoleName role = RoleName.valueOf(fields[2]);
            long expiresAt = Long.parseLong(fields[3]);

            if (Instant.now().getEpochSecond() > expiresAt) {
                throw new UnauthorizedException("Authentication token has expired");
            }
            return new AuthenticatedUser(userId, email, role);
        } catch (IllegalArgumentException ex) {
            throw new UnauthorizedException("Invalid claims in authentication token");
        }
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    private byte[] sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretKeyBytes, HMAC_ALGORITHM));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to sign token", ex);
        }
    }
}
