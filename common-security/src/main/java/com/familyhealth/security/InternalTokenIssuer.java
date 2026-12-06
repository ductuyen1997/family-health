package com.familyhealth.security;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Clock;
import java.time.Instant;

/**
 * Mints short-lived HS256 tokens for calls between services.
 * <ul>
 *   <li>account token: {@code sub} = account id, {@code scope} = {@value #ACCOUNT_SCOPE}. The callee only
 *       returns or changes that account's data.</li>
 *   <li>service token: {@code sub} = calling service, {@code scope} = {@value #SERVICE_SCOPE}. For work that
 *       isn't done for a signed-in user (login, scheduled reminders).</li>
 * </ul>
 */
public class InternalTokenIssuer {

    public static final String ACCOUNT_SCOPE = "account";
    public static final String SERVICE_SCOPE = "service";

    private final JwtEncoder encoder;
    private final InternalJwtProperties properties;
    private final String serviceName;
    private final Clock clock;

    public InternalTokenIssuer(JwtEncoder encoder, InternalJwtProperties properties, String serviceName, Clock clock) {
        this.encoder = encoder;
        this.properties = properties;
        this.serviceName = serviceName;
        this.clock = clock;
    }

    public String forAccount(long accountId) {
        return encode(String.valueOf(accountId), ACCOUNT_SCOPE);
    }

    public String forService() {
        return encode(serviceName, SERVICE_SCOPE);
    }

    private String encode(String subject, String scope) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(serviceName)
                .audience(java.util.List.of(properties.audience()))
                .subject(subject)
                .claim("scope", scope)
                .issuedAt(now)
                .expiresAt(now.plus(properties.ttl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
