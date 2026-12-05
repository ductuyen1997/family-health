package com.familyhealth.web.security;

import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.BackendException;
import com.familyhealth.web.client.Views;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

import java.util.List;

/** Checks email/password with user-service (which holds the BCrypt hashes). */
@Component
public class RemoteAuthenticationProvider implements AuthenticationProvider {

    private final BackendClient backend;

    public RemoteAuthenticationProvider(BackendClient backend) {
        this.backend = backend;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        String email = authentication.getName();
        String password = String.valueOf(authentication.getCredentials());
        Views.User user;
        try {
            user = backend.authenticate(email, password);
        } catch (BackendException e) {
            if (e.getStatus().value() == 401 || e.getStatus().value() == 400) {
                throw new BadCredentialsException("Invalid email or password");
            }
            throw new AuthenticationServiceException("Login is temporarily unavailable", e);
        }
        return authenticated(new AccountPrincipal(user.id(), user.email(), user.fullName()));
    }

    public static UsernamePasswordAuthenticationToken authenticated(AccountPrincipal principal) {
        return UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
