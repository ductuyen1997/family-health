package com.familyhealth.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);

    Optional<UserAccount> findByDeviceTokenHash(String deviceTokenHash);

    boolean existsByEmailIgnoreCase(String email);
}
