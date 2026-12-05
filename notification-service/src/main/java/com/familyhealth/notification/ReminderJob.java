package com.familyhealth.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Every minute: collect due reminders, skip ones already sent, email the account owner.
 * A reminder whose email fails is not logged, so it is retried on the next run (within its window).
 */
@Component
class ReminderJob {

    private static final Logger log = LoggerFactory.getLogger(ReminderJob.class);

    private final ServiceClients clients;
    private final EmailSender emailSender;
    private final SentNotificationRepository sentLog;
    private final ZoneId zone;

    ReminderJob(ServiceClients clients, EmailSender emailSender, SentNotificationRepository sentLog,
                @Value("${app.timezone:}") String timezone) {
        this.clients = clients;
        this.emailSender = emailSender;
        this.sentLog = sentLog;
        this.zone = timezone == null || timezone.isBlank() ? ZoneId.systemDefault() : ZoneId.of(timezone);
    }

    @Scheduled(initialDelayString = "${app.reminders.initial-delay-ms:30000}",
               fixedDelayString = "${app.reminders.interval-ms:60000}")
    void run() {
        LocalDateTime now = LocalDateTime.now(zone);
        List<Reminder> due = new ArrayList<>();
        collect(due, "medications", () -> ReminderPlanner.medications(clients.medicationsWithReminders(), now));
        collect(due, "appointments", () -> ReminderPlanner.appointments(
                clients.appointmentsBetween(now, now.plusHours(ReminderPlanner.APPOINTMENT_LEAD_HOURS)), now));
        collect(due, "vaccinations", () -> ReminderPlanner.vaccinations(
                clients.vaccinationsDue(now.toLocalDate(), now.toLocalDate().plusDays(ReminderPlanner.VACCINE_LEAD_DAYS)),
                now.toLocalDate()));

        Map<Long, Dtos.Member> memberCache = new HashMap<>();
        Map<Long, Dtos.User> userCache = new HashMap<>();
        for (Reminder reminder : due) {
            if (sentLog.existsByReminderKey(reminder.key())) continue;
            try {
                Dtos.Member member = memberCache.computeIfAbsent(reminder.memberId(), clients::member);
                Dtos.User user = userCache.computeIfAbsent(member.accountId(), clients::user);
                if (user.notifyByEmail()) {
                    emailSender.send(user.email(), user.fullName(), reminder.subject(),
                            reminder.body().replace("{member}", member.fullName()));
                    log.info("Sent {} reminder {} to account {}", reminder.kind(), reminder.key(), user.id());
                }
                record(reminder, member, user); // also recorded when emails are off, so it isn't re-evaluated
            } catch (RuntimeException e) {
                log.warn("Reminder {} failed, will retry: {}", reminder.key(), e.getMessage());
            }
        }
    }

    private void collect(List<Reminder> into, String what, Supplier<List<Reminder>> source) {
        try {
            into.addAll(source.get());
        } catch (RuntimeException e) {
            log.warn("Could not load {} reminders: {}", what, e.getMessage());
        }
    }

    private void record(Reminder reminder, Dtos.Member member, Dtos.User user) {
        SentNotification sent = new SentNotification();
        sent.setReminderKey(reminder.key());
        sent.setKind(reminder.kind());
        sent.setAccountId(user.id());
        sent.setMemberId(member.id());
        sent.setRecipient(user.notifyByEmail() ? user.email() : null);
        sent.setSubject(reminder.subject().replace("{member}", member.fullName()));
        try {
            sentLog.save(sent);
        } catch (DataIntegrityViolationException e) {
            // another instance logged it first
        }
    }
}
