package com.familyhealth.notification;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Log of sent reminders; the unique key prevents duplicates across job runs and restarts. */
@Entity
@Table(name = "sent_notifications", indexes = @Index(columnList = "accountId,sentAt"))
@Getter
@Setter
@NoArgsConstructor
public class SentNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reminderKey;

    private String kind;
    private Long accountId;
    private Long memberId;
    private String recipient;
    private String subject;
    private Instant sentAt = Instant.now();
}
