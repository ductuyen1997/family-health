package com.familyhealth.user;

import com.familyhealth.security.InternalCaller;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Internal API used by web-app (login/register/settings) and notification-service (email lookup).
 * Not routed through the gateway; password hashes never leave this service. Requires an internal JWT:
 * register/authenticate/device-token resolve need a service token (see app.jwt.service-paths), and an
 * account token can only read or change its own account.
 */
@RestController
@RequestMapping("/internal/users")
public class UserController {

    public record UserView(Long id, String email, String fullName, boolean notifyByEmail, boolean hasDeviceToken) {
        static UserView of(UserAccount u) {
            return new UserView(u.getId(), u.getEmail(), u.getFullName(), u.isNotifyByEmail(), u.getDeviceTokenHash() != null);
        }
    }

    public record RegisterRequest(@NotBlank @Email String email,
                                  @NotBlank @Size(min = 8, max = 100) String password,
                                  @NotBlank @Size(max = 100) String fullName) {}

    public record Credentials(@NotBlank String email, @NotBlank String password) {}

    public record SettingsRequest(@NotBlank @Size(max = 100) String fullName, boolean notifyByEmail) {}

    public record TokenRequest(@NotBlank String token) {}

    public record TokenResponse(String token) {}

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final InternalCaller caller;

    public UserController(UserAccountRepository repository, PasswordEncoder passwordEncoder, InternalCaller caller) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.caller = caller;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView register(@Valid @RequestBody RegisterRequest request) {
        if (repository.existsByEmailIgnoreCase(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        UserAccount user = new UserAccount();
        user.setEmail(request.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFullName(request.fullName().trim());
        return UserView.of(repository.save(user));
    }

    @PostMapping("/authenticate")
    public UserView authenticate(@Valid @RequestBody Credentials credentials) {
        return repository.findByEmailIgnoreCase(credentials.email().trim())
                .filter(u -> passwordEncoder.matches(credentials.password(), u.getPasswordHash()))
                .map(UserView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bad credentials"));
    }

    @GetMapping("/{id}")
    public UserView get(@PathVariable Long id) {
        return UserView.of(find(id));
    }

    @PutMapping("/{id}/settings")
    @Transactional
    public UserView updateSettings(@PathVariable Long id, @Valid @RequestBody SettingsRequest request) {
        UserAccount user = find(id);
        user.setFullName(request.fullName().trim());
        user.setNotifyByEmail(request.notifyByEmail());
        return UserView.of(user);
    }

    /** Creates (or replaces) the device token. The plain token is returned only here. */
    @PostMapping("/{id}/device-token")
    @Transactional
    public TokenResponse newDeviceToken(@PathVariable Long id) {
        UserAccount user = find(id);
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = "fh_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.setDeviceTokenHash(sha256(token));
        return new TokenResponse(token);
    }

    @DeleteMapping("/{id}/device-token")
    @Transactional
    public void revokeDeviceToken(@PathVariable Long id) {
        find(id).setDeviceTokenHash(null);
    }

    @PostMapping("/device-token/resolve")
    public UserView resolveDeviceToken(@Valid @RequestBody TokenRequest request) {
        return repository.findByDeviceTokenHash(sha256(request.token()))
                .map(UserView::of)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid device token"));
    }

    private UserAccount find(Long id) {
        caller.requireAccount(id);
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User " + id + " not found"));
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
