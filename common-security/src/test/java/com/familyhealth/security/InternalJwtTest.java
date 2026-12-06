package com.familyhealth.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.BadJwtException;

import javax.crypto.SecretKey;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InternalJwtTest {

    private static final String SECRET = "test-only-secret-0123456789-abcdefghijklmnop";
    private final InternalJwtAutoConfiguration config = new InternalJwtAutoConfiguration();

    private InternalJwtProperties props(String secret, String audience) {
        return new InternalJwtProperties(secret, Duration.ofMinutes(2), audience, List.of());
    }

    private InternalTokenIssuer issuer(String secret, String audience, Clock clock) {
        InternalJwtProperties p = props(secret, audience);
        return new InternalTokenIssuer(config.internalJwtEncoder(config.internalJwtKey(p)), p, "web-app", clock);
    }

    private JwtDecoder decoder() {
        InternalJwtProperties p = props(SECRET, null);
        SecretKey key = config.internalJwtKey(p);
        return config.internalJwtDecoder(key, p);
    }

    @Test
    void accountTokenRoundTrips() {
        Jwt jwt = decoder().decode(issuer(SECRET, null, Clock.systemUTC()).forAccount(42));
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("scope")).isEqualTo("account");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("web-app");
        assertThat(jwt.getAudience()).containsExactly("family-health-internal");
    }

    @Test
    void serviceTokenNamesTheService() {
        Jwt jwt = decoder().decode(issuer(SECRET, null, Clock.systemUTC()).forService());
        assertThat(jwt.getSubject()).isEqualTo("web-app");
        assertThat(jwt.getClaimAsString("scope")).isEqualTo("service");
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String token = issuer("another-secret-0123456789-abcdefghijklmnopq", null, Clock.systemUTC()).forAccount(1);
        assertThatThrownBy(() -> decoder().decode(token)).isInstanceOf(BadJwtException.class);
    }

    @Test
    void tokenForAnotherAudienceIsRejected() {
        String token = issuer(SECRET, "someone-else", Clock.systemUTC()).forAccount(1);
        assertThatThrownBy(() -> decoder().decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        Clock tenMinutesAgo = Clock.fixed(Instant.now().minus(Duration.ofMinutes(10)), ZoneOffset.UTC);
        String token = issuer(SECRET, null, tenMinutesAgo).forAccount(1);
        assertThatThrownBy(() -> decoder().decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> config.internalJwtKey(props("too-short", null)))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> config.internalJwtKey(props(null, null))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void interceptorUsesResolverThenCallContextOverride() throws Exception {
        InternalJwtInterceptor interceptor = new InternalJwtInterceptor(issuer(SECRET, null, Clock.systemUTC()), () -> Optional.of(7L));
        JwtDecoder decoder = decoder();

        assertThat(decoder.decode(send(interceptor)).getSubject()).isEqualTo("7");
        assertThat(CallContext.asAccount(9, () -> decoder.decode(send(interceptor)).getSubject())).isEqualTo("9");
        assertThat(CallContext.asService(() -> decoder.decode(send(interceptor)).getClaimAsString("scope"))).isEqualTo("service");
        // override is cleared afterwards
        assertThat(decoder.decode(send(interceptor)).getSubject()).isEqualTo("7");
    }

    private static String send(InternalJwtInterceptor interceptor) {
        MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("http://member-service/api/members"));
        AtomicReference<String> header = new AtomicReference<>();
        try {
            interceptor.intercept(request, new byte[0], (req, body) -> {
                header.set(req.getHeaders().getFirst(HttpHeaders.AUTHORIZATION));
                return new MockClientHttpResponse(new byte[0], 200);
            });
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        assertThat(header.get()).startsWith("Bearer ");
        return header.get().substring(7);
    }
}
