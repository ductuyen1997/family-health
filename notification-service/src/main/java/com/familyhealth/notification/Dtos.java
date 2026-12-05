package com.familyhealth.notification;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Read-only views of other services' data (unknown JSON fields are ignored). */
final class Dtos {
    private Dtos() {}

    record Medication(Long id, Long memberId, String name, String dosage, String reminderTimes) {}

    record Appointment(Long id, Long memberId, String doctorName, String specialty, LocalDateTime scheduledAt,
                       String location, String notes) {}

    record Vaccination(Long id, Long memberId, String vaccineName, Integer doseNumber, LocalDate dueDate) {}

    record Member(Long id, Long accountId, String fullName) {}

    record User(Long id, String email, String fullName, boolean notifyByEmail) {}
}
