package com.familyhealth.user;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_accounts")
@Getter
@Setter
@NoArgsConstructor
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String fullName;

    /** Master switch for reminder emails. */
    private boolean notifyByEmail = true;

    /** SHA-256 of the wearable/device ingestion token; the plain token is shown to the user once. */
    @Column(unique = true)
    private String deviceTokenHash;

    private Instant createdAt = Instant.now();
}
