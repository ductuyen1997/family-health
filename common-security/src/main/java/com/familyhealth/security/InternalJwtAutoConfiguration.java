package com.familyhealth.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.security.oauth2.resource.servlet.OAuth2ResourceServerAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Clock;

/**
 * Internal JWT support for every service that depends on this module:
 * <ul>
 *   <li>{@link InternalTokenIssuer} and {@link InternalJwtInterceptor} for outgoing calls,</li>
 *   <li>a {@link JwtDecoder} that checks signature, expiry and audience, and</li>
 *   <li>unless the application defines its own {@link SecurityFilterChain} (web-app does), a stateless chain
 *       that requires a valid internal JWT on every endpoint except health checks.</li>
 * </ul>
 */
@AutoConfiguration(before = {SecurityAutoConfiguration.class, UserDetailsServiceAutoConfiguration.class,
        OAuth2ResourceServerAutoConfiguration.class},
        beforeName = "org.springframework.boot.actuate.autoconfigure.security.servlet.ManagementWebSecurityAutoConfiguration")
@EnableConfigurationProperties(InternalJwtProperties.class)
public class InternalJwtAutoConfiguration {

    static final int MIN_SECRET_BYTES = 32;

    @Bean
    SecretKey internalJwtKey(InternalJwtProperties properties) {
        String secret = properties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("app.jwt.secret (env JWT_SECRET) must be set to at least " + MIN_SECRET_BYTES
                    + " bytes, the same value on every service. Generate one with: openssl rand -base64 48");
        }
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    @ConditionalOnMissingBean
    JwtEncoder internalJwtEncoder(SecretKey internalJwtKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(internalJwtKey));
    }

    @Bean
    @ConditionalOnMissingBean
    JwtDecoder internalJwtDecoder(SecretKey internalJwtKey, InternalJwtProperties properties) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(internalJwtKey).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> audience = new JwtClaimValidator<java.util.List<String>>(JwtClaimNames.AUD,
                aud -> aud != null && aud.contains(properties.audience()));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefault(), audience));
        return decoder;
    }

    @Bean
    @ConditionalOnMissingBean
    InternalTokenIssuer internalTokenIssuer(JwtEncoder encoder, InternalJwtProperties properties,
                                            @Value("${spring.application.name:unknown-service}") String serviceName) {
        return new InternalTokenIssuer(encoder, properties, serviceName, Clock.systemUTC());
    }

    /** Default: act for the account named in the incoming internal JWT, if any. */
    @Bean
    @ConditionalOnMissingBean
    AccountIdResolver accountIdResolver() {
        return InternalCaller::accountIdFromSecurityContext;
    }

    @Bean
    @ConditionalOnMissingBean
    InternalJwtInterceptor internalJwtInterceptor(InternalTokenIssuer issuer, AccountIdResolver resolver) {
        return new InternalJwtInterceptor(issuer, resolver);
    }

    @Bean
    @ConditionalOnMissingBean
    InternalCaller internalCaller() {
        return new InternalCaller();
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    static class ResourceServerConfiguration {

        @Bean
        SecurityFilterChain internalJwtSecurityFilterChain(HttpSecurity http, InternalJwtProperties properties) throws Exception {
            http
                .csrf(csrf -> csrf.disable()) // no cookies or sessions: every call carries a bearer token
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info", "/error").permitAll();
                    if (!properties.servicePaths().isEmpty()) {
                        auth.requestMatchers(properties.servicePaths().toArray(String[]::new))
                            .hasAuthority("SCOPE_" + InternalTokenIssuer.SERVICE_SCOPE);
                    }
                    auth.anyRequest().authenticated();
                })
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults()));
            return http.build();
        }
    }
}
