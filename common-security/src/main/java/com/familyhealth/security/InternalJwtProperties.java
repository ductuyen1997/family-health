package com.familyhealth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/**
 * Settings for the JWTs the services use to call each other ({@code app.jwt.*}).
 *
 * @param secret       shared HMAC key, at least 32 bytes (env {@code JWT_SECRET}); the same value on every service
 * @param ttl          lifetime of each token; tokens are minted per request, so keep it short
 * @param audience     required {@code aud} claim
 * @param servicePaths paths only a service token (not one acting for an account) may call, e.g. login or
 *                     cross-account reminder queries
 */
@ConfigurationProperties("app.jwt")
public record InternalJwtProperties(String secret, Duration ttl, String audience, List<String> servicePaths) {

    public InternalJwtProperties {
        if (ttl == null) ttl = Duration.ofMinutes(2);
        if (audience == null || audience.isBlank()) audience = "family-health-internal";
        if (servicePaths == null) servicePaths = List.of();
    }
}
