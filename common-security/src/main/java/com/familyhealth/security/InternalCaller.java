package com.familyhealth.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

/** Who called this service, according to the verified internal JWT of the current request. */
public class InternalCaller {

    /** The account the caller acts for, or empty for a service token (or no token). */
    public Optional<Long> accountId() {
        return accountIdFromSecurityContext();
    }

    /** True if the caller is acting for {@code ownerAccountId}, or is a service. */
    public boolean canAccess(Long ownerAccountId) {
        Optional<Long> account = accountId();
        return account.isEmpty() || account.get().equals(ownerAccountId);
    }

    /** Rejects with 403 when an account token asks for another account's data. */
    public void requireAccount(Long accountId) {
        if (!canAccess(accountId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Token does not grant access to account " + accountId);
        }
    }

    static Optional<Long> accountIdFromSecurityContext() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt
                && jwt.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("SCOPE_" + InternalTokenIssuer.ACCOUNT_SCOPE))) {
            try {
                return Optional.of(Long.parseLong(jwt.getToken().getSubject()));
            } catch (NumberFormatException e) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Malformed account token");
            }
        }
        return Optional.empty();
    }
}
