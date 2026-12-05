package com.familyhealth.health;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "appointments", indexes = @Index(columnList = "memberId,scheduledAt"))
@Getter
@Setter
@NoArgsConstructor
public class Appointment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private Long memberId;

    @NotBlank
    private String doctorName;

    private String specialty;

    @NotNull
    private LocalDateTime scheduledAt;

    private String location;

    /** SCHEDULED, COMPLETED, CANCELLED */
    private String status = "SCHEDULED";

    @Column(length = 2000)
    private String notes;

    /** Email a reminder 24 hours before. */
    private boolean remindersEnabled = true;
}
