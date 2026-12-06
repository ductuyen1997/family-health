package com.familyhealth.security;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;
import java.util.Optional;

/**
 * Adds {@code Authorization: Bearer <internal JWT>} to outgoing calls to other services: an account token
 * when the call is made for an account, otherwise a service token. Register it on the load-balanced
 * {@code RestClient.Builder} only (never on clients that call external APIs).
 */
public class InternalJwtInterceptor implements ClientHttpRequestInterceptor {

    private final InternalTokenIssuer issuer;
    private final AccountIdResolver resolver;

    public InternalJwtInterceptor(InternalTokenIssuer issuer, AccountIdResolver resolver) {
        this.issuer = issuer;
        this.resolver = resolver;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
        if (!request.getHeaders().containsKey(HttpHeaders.AUTHORIZATION)) {
            Optional<Long> override = CallContext.override();
            Optional<Long> account = override != null ? override : resolver.currentAccountId();
            String token = account.map(issuer::forAccount).orElseGet(issuer::forService);
            request.getHeaders().setBearerAuth(token);
        }
        return execution.execute(request, body);
    }
}
