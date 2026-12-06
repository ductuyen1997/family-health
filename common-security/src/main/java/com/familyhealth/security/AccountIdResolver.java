package com.familyhealth.security;

import java.util.Optional;

/**
 * Finds the account the current request acts for, so outgoing calls carry an account token.
 * The default reads the incoming internal JWT (propagation); web-app replaces it to read the logged-in user.
 */
@FunctionalInterface
public interface AccountIdResolver {
    Optional<Long> currentAccountId();
}
