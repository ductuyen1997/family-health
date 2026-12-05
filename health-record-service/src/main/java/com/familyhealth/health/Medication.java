package com.familyhealth.health;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "medications", indexes = @Index(columnList = "memberId"))
@Getter
@Setter
@NoArgsConstructor
public class Medication {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private Long memberId;

    @NotBlank
    private String name;

    /** e.g. "500 mg" */
    private String dosage;

    /** e.g. "twice daily" */
    private String frequency;

    private LocalDate startDate;

    /** Null while the medication is still being taken. */
    private LocalDate endDate;

    private String prescribedBy;

    @Column(length = 2000)
    private String notes;

    /** Send an email reminder at each of {@link #reminderTimes}. */
    private boolean remindersEnabled;

    /** Comma-separated 24h times, e.g. "08:00,20:00". */
    @Pattern(regexp = "^$|^([01]\\d|2[0-3]):[0-5]\\d(\\s*,\\s*([01]\\d|2[0-3]):[0-5]\\d)*$",
             message = "use HH:mm times separated by commas, e.g. 08:00,20:00")
    private String reminderTimes;

    public boolean isActive() {
        LocalDate today = LocalDate.now();
        return (startDate == null || !startDate.isAfter(today)) && (endDate == null || !endDate.isBefore(today));
    }

    public List<LocalTime> reminderTimeList() {
        if (reminderTimes == null || reminderTimes.isBlank()) return List.of();
        return Arrays.stream(reminderTimes.split(",")).map(String::trim).map(LocalTime::parse).sorted().toList();
    }
}
