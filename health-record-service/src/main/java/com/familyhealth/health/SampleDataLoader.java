package com.familyhealth.health;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Random;

import static com.familyhealth.health.MetricType.*;

/**
 * Seeds demo records for members 1-3 (the demo family seeded by member-service).
 * Disable with app.seed-sample-data=false.
 */
@Component
@ConditionalOnProperty(name = "app.seed-sample-data", havingValue = "true", matchIfMissing = true)
public class SampleDataLoader implements CommandLineRunner {

    private final MedicationRepository medications;
    private final VitalSignRepository vitals;
    private final AppointmentRepository appointments;
    private final VaccinationRepository vaccinations;

    public SampleDataLoader(MedicationRepository medications, VitalSignRepository vitals,
                            AppointmentRepository appointments, VaccinationRepository vaccinations) {
        this.medications = medications;
        this.vitals = vitals;
        this.appointments = appointments;
        this.vaccinations = vaccinations;
    }

    @Override
    public void run(String... args) {
        if (medications.count() + vitals.count() + appointments.count() + vaccinations.count() > 0) return;
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        Random rnd = new Random(42);

        medications.save(med(1L, "Lisinopril", "10 mg", "once daily", today.minusMonths(8), null, "Dr. Tran", "08:00"));
        medications.save(med(1L, "Azithromycin", "250 mg", "once daily", today.minusMonths(3), today.minusMonths(3).plusDays(5), "Dr. Tran", null));
        medications.save(med(2L, "Vitamin D3", "1000 IU", "once daily", today.minusMonths(2), null, "Dr. Le", "07:30"));
        medications.save(med(3L, "Children's cetirizine", "5 mg", "as needed", today.minusWeeks(3), null, "Dr. Pham", null));

        // 30 days of data for Alex (BP trending down on medication) and Mai; a few readings for Bao.
        for (int d = 29; d >= 0; d--) {
            LocalDateTime morning = now.minusDays(d).withHour(7).withMinute(15);
            vitals.save(vital(1L, BLOOD_PRESSURE, 142 - (29 - d) * 0.4 + rnd.nextInt(5), 90 - (29 - d) * 0.2 + rnd.nextInt(3), morning, VitalSign.Source.MANUAL, null));
            vitals.save(vital(1L, HEART_RATE, 64 + rnd.nextInt(10), null, morning, VitalSign.Source.WEARABLE, "Apple Watch"));
            vitals.save(vital(1L, STEPS, 5000 + rnd.nextInt(7000), null, morning.withHour(23).withMinute(0), VitalSign.Source.WEARABLE, "Apple Watch"));
            vitals.save(vital(1L, SLEEP, 5.5 + rnd.nextInt(30) / 10.0, null, morning, VitalSign.Source.WEARABLE, "Apple Watch"));
            vitals.save(vital(2L, STEPS, 7000 + rnd.nextInt(5000), null, morning.withHour(23).withMinute(0), VitalSign.Source.WEARABLE, "Fitbit Charge 6"));
            vitals.save(vital(2L, SLEEP, 6.5 + rnd.nextInt(20) / 10.0, null, morning, VitalSign.Source.WEARABLE, "Fitbit Charge 6"));
            if (d % 7 == 0) {
                vitals.save(vital(1L, WEIGHT, 83.0 - (29 - d) * 0.03, null, morning, VitalSign.Source.MANUAL, null));
                vitals.save(vital(2L, WEIGHT, 56.0 + rnd.nextInt(5) / 10.0, null, morning, VitalSign.Source.MANUAL, null));
            }
            if (d % 3 == 0) vitals.save(vital(2L, BLOOD_GLUCOSE, 88 + rnd.nextInt(15), null, morning, VitalSign.Source.MANUAL, null));
        }
        vitals.save(vital(1L, HEIGHT, 175, null, now.minusMonths(6), VitalSign.Source.MANUAL, null));
        vitals.save(vital(2L, HEIGHT, 162, null, now.minusMonths(6), VitalSign.Source.MANUAL, null));
        vitals.save(vital(3L, HEIGHT, 112, null, now.minusMonths(6), VitalSign.Source.MANUAL, null));
        vitals.save(vital(3L, HEIGHT, 118, null, now.minusDays(10), VitalSign.Source.MANUAL, null));
        vitals.save(vital(3L, WEIGHT, 21.5, null, now.minusDays(10), VitalSign.Source.MANUAL, null));
        vitals.save(vital(3L, TEMPERATURE, 38.2, null, now.minusDays(1), VitalSign.Source.MANUAL, null));
        vitals.save(vital(3L, TEMPERATURE, 37.1, null, now.minusHours(6), VitalSign.Source.MANUAL, null));

        appointments.save(appt(1L, "Dr. Tran", "Cardiology", now.plusDays(10).withHour(9).withMinute(30), "SCHEDULED", "Blood pressure follow-up"));
        appointments.save(appt(2L, "Dr. Le", "General practice", now.minusMonths(1).withHour(14).withMinute(0), "COMPLETED", "Annual check-up, low vitamin D"));
        appointments.save(appt(3L, "Dr. Pham", "Pediatrics", now.plusDays(3).withHour(16).withMinute(0), "SCHEDULED", "Fever follow-up"));

        vaccinations.save(vax(3L, "MMR", 1, today.minusYears(6), today.minusYears(6)));
        vaccinations.save(vax(3L, "MMR", 2, today.plusDays(5), null));
        vaccinations.save(vax(3L, "DTaP", 5, today.plusMonths(2), null));
        vaccinations.save(vax(1L, "Influenza (seasonal)", 1, today.minusDays(3), null));
        vaccinations.save(vax(2L, "Influenza (seasonal)", 1, today.minusMonths(1), today.minusMonths(1)));
    }

    private static Medication med(Long memberId, String name, String dosage, String frequency,
                                  LocalDate start, LocalDate end, String doctor, String reminderTimes) {
        Medication m = new Medication();
        m.setMemberId(memberId);
        m.setName(name);
        m.setDosage(dosage);
        m.setFrequency(frequency);
        m.setStartDate(start);
        m.setEndDate(end);
        m.setPrescribedBy(doctor);
        m.setReminderTimes(reminderTimes);
        m.setRemindersEnabled(reminderTimes != null);
        return m;
    }

    private static VitalSign vital(Long memberId, MetricType type, double value, Double value2, LocalDateTime at,
                                   VitalSign.Source source, String device) {
        VitalSign v = new VitalSign();
        v.setMemberId(memberId);
        v.setType(type);
        v.setValue(type == BLOOD_PRESSURE ? Math.round(value) : Math.round(value * 10) / 10.0);
        v.setValue2(value2 == null ? null : (double) Math.round(value2));
        v.setUnit(type.getDefaultUnit());
        v.setMeasuredAt(at);
        v.setSource(source);
        v.setDeviceName(device);
        return v;
    }

    private static Appointment appt(Long memberId, String doctor, String specialty, LocalDateTime at,
                                    String status, String notes) {
        Appointment a = new Appointment();
        a.setMemberId(memberId);
        a.setDoctorName(doctor);
        a.setSpecialty(specialty);
        a.setScheduledAt(at);
        a.setStatus(status);
        a.setNotes(notes);
        return a;
    }

    private static Vaccination vax(Long memberId, String name, int dose, LocalDate due, LocalDate given) {
        Vaccination v = new Vaccination();
        v.setMemberId(memberId);
        v.setVaccineName(name);
        v.setDoseNumber(dose);
        v.setDueDate(due);
        v.setDateGiven(given);
        return v;
    }
}
