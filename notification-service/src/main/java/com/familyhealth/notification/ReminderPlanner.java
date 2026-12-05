package com.familyhealth.notification;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Pure logic: decides which reminders are due at a given moment. */
final class ReminderPlanner {

    /** A medication reminder is still sent if the job runs up to this late (e.g. after a restart). */
    static final int MEDICATION_GRACE_MINUTES = 30;
    static final int APPOINTMENT_LEAD_HOURS = 24;
    static final int VACCINE_LEAD_DAYS = 7;

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("EEE d MMM yyyy 'at' HH:mm");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy");

    private ReminderPlanner() {}

    static List<Reminder> medications(List<Dtos.Medication> meds, LocalDateTime now) {
        List<Reminder> due = new ArrayList<>();
        LocalDateTime windowStart = now.minusMinutes(MEDICATION_GRACE_MINUTES);
        for (Dtos.Medication m : meds) {
            if (m.reminderTimes() == null || m.reminderTimes().isBlank()) continue;
            for (String raw : m.reminderTimes().split(",")) {
                LocalTime time;
                try {
                    time = LocalTime.parse(raw.trim());
                } catch (RuntimeException e) {
                    continue;
                }
                // Check today and yesterday so a 23:50 reminder is still caught at 00:05.
                for (LocalDate day : List.of(now.toLocalDate(), now.toLocalDate().minusDays(1))) {
                    LocalDateTime at = day.atTime(time);
                    if (at.isAfter(windowStart) && !at.isAfter(now)) {
                        String dose = m.dosage() == null || m.dosage().isBlank() ? "" : " (" + m.dosage() + ")";
                        due.add(new Reminder("med:" + m.id() + ":" + at, "MEDICATION", m.memberId(),
                                "Medication reminder: " + m.name(),
                                "It's time for {member} to take " + m.name() + dose + " - scheduled for "
                                        + time + "."));
                    }
                }
            }
        }
        return due;
    }

    static List<Reminder> appointments(List<Dtos.Appointment> appointments, LocalDateTime now) {
        List<Reminder> due = new ArrayList<>();
        for (Dtos.Appointment a : appointments) {
            if (a.scheduledAt() == null || !a.scheduledAt().isAfter(now)
                    || a.scheduledAt().isAfter(now.plusHours(APPOINTMENT_LEAD_HOURS))) continue;
            StringBuilder body = new StringBuilder("{member} has an appointment with " + a.doctorName());
            if (a.specialty() != null && !a.specialty().isBlank()) body.append(" (").append(a.specialty()).append(")");
            body.append(" on ").append(a.scheduledAt().format(WHEN)).append('.');
            if (a.location() != null && !a.location().isBlank()) body.append("\nLocation: ").append(a.location());
            if (a.notes() != null && !a.notes().isBlank()) body.append("\nNotes: ").append(a.notes());
            due.add(new Reminder("appt:" + a.id() + ":24h:" + a.scheduledAt(), "APPOINTMENT", a.memberId(),
                    "Appointment tomorrow: " + a.doctorName(), body.toString()));
        }
        return due;
    }

    static List<Reminder> vaccinations(List<Dtos.Vaccination> vaccinations, LocalDate today) {
        List<Reminder> due = new ArrayList<>();
        for (Dtos.Vaccination v : vaccinations) {
            if (v.dueDate() == null || v.dueDate().isBefore(today)
                    || v.dueDate().isAfter(today.plusDays(VACCINE_LEAD_DAYS))) continue;
            String name = v.vaccineName() + (v.doseNumber() == null ? "" : " dose " + v.doseNumber());
            boolean dueToday = v.dueDate().equals(today);
            due.add(new Reminder(
                    "vax:" + v.id() + ":" + (dueToday ? "today" : "week") + ":" + v.dueDate(), "VACCINATION", v.memberId(),
                    dueToday ? "Vaccine due today: " + name : "Vaccine due soon: " + name,
                    "{member}'s " + name + " vaccine is due " + (dueToday ? "today" : "on " + v.dueDate().format(DAY))
                            + ". Contact your clinic to book it if you haven't already."));
        }
        return due;
    }
}
