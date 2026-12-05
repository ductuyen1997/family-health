package com.familyhealth.notification;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReminderPlannerTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 4, 8, 10);

    @Test
    void medicationDueWithinGraceWindow() {
        var meds = List.of(new Dtos.Medication(1L, 7L, "Lisinopril", "10 mg", "08:00, 20:00"));
        List<Reminder> due = ReminderPlanner.medications(meds, NOW);
        assertThat(due).singleElement().satisfies(r -> {
            assertThat(r.key()).isEqualTo("med:1:2026-12-04T08:00");
            assertThat(r.memberId()).isEqualTo(7L);
            assertThat(r.body()).contains("Lisinopril (10 mg)");
        });
    }

    @Test
    void medicationNotDueBeforeTimeOrAfterGrace() {
        var meds = List.of(new Dtos.Medication(1L, 7L, "X", null, "08:20,07:30"));
        assertThat(ReminderPlanner.medications(meds, NOW)).isEmpty();
    }

    @Test
    void lateEveningReminderCaughtAfterMidnight() {
        var meds = List.of(new Dtos.Medication(2L, 7L, "X", null, "23:55"));
        List<Reminder> due = ReminderPlanner.medications(meds, LocalDateTime.of(2026, 12, 5, 0, 5));
        assertThat(due).extracting(Reminder::key).containsExactly("med:2:2026-12-04T23:55");
    }

    @Test
    void invalidReminderTimeIsIgnored() {
        var meds = List.of(new Dtos.Medication(3L, 7L, "X", null, "8am,08:05"));
        assertThat(ReminderPlanner.medications(meds, NOW)).extracting(Reminder::key)
                .containsExactly("med:3:2026-12-04T08:05");
    }

    @Test
    void appointmentWithin24Hours() {
        var appts = List.of(
                new Dtos.Appointment(1L, 7L, "Dr. Tran", "Cardiology", NOW.plusHours(20), "Clinic A", null),
                new Dtos.Appointment(2L, 7L, "Dr. Le", null, NOW.plusHours(30), null, null),
                new Dtos.Appointment(3L, 7L, "Dr. Pham", null, NOW.minusHours(1), null, null));
        assertThat(ReminderPlanner.appointments(appts, NOW)).singleElement().satisfies(r -> {
            assertThat(r.key()).startsWith("appt:1:24h:");
            assertThat(r.body()).contains("Dr. Tran (Cardiology)").contains("Location: Clinic A");
        });
    }

    @Test
    void vaccineWeekAheadAndDueToday() {
        LocalDate today = NOW.toLocalDate();
        var vax = List.of(
                new Dtos.Vaccination(1L, 7L, "MMR", 2, today.plusDays(5)),
                new Dtos.Vaccination(2L, 7L, "Flu", null, today),
                new Dtos.Vaccination(3L, 7L, "DTaP", 5, today.plusDays(30)));
        assertThat(ReminderPlanner.vaccinations(vax, today)).extracting(Reminder::key)
                .containsExactly("vax:1:week:" + today.plusDays(5), "vax:2:today:" + today);
    }
}
