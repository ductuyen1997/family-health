package com.familyhealth.notification;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SentNotificationRepository extends JpaRepository<SentNotification, Long> {
    boolean existsByReminderKey(String reminderKey);

    List<SentNotification> findTop50ByAccountIdOrderBySentAtDesc(Long accountId);
}
