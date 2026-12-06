package com.familyhealth.web.security;

import com.familyhealth.security.AccountIdResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/** Backend calls made while serving a logged-in user carry an account token for that user. */
@Configuration
public class InternalJwtConfig {

    @Bean
    AccountIdResolver accountIdResolver() {
        return () -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            return auth != null && auth.getPrincipal() instanceof AccountPrincipal user
                    ? Optional.of(user.id())
                    : Optional.empty();
        };
    }
}
