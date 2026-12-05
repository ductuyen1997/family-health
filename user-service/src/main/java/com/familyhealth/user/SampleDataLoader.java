package com.familyhealth.user;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Seeds the demo account (id 1) that owns the demo family. Disable with app.seed-sample-data=false. */
@Component
@ConditionalOnProperty(name = "app.seed-sample-data", havingValue = "true", matchIfMissing = true)
public class SampleDataLoader implements CommandLineRunner {

    private final UserAccountRepository repository;
    private final PasswordEncoder passwordEncoder;

    public SampleDataLoader(UserAccountRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        if (repository.count() > 0) return;
        UserAccount demo = new UserAccount();
        demo.setEmail("demo@familyhealth.local");
        demo.setPasswordHash(passwordEncoder.encode("demo1234"));
        demo.setFullName("Alex Nguyen");
        repository.save(demo);
    }
}
