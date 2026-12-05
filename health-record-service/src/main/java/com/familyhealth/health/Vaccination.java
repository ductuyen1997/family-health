package com.familyhealth.health;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** A vaccine dose: scheduled (dueDate set, dateGiven empty) or completed (dateGiven set). */
@Entity
@Table(name = "vaccinations", indexes = @Index(columnList = "memberId,dueDate"))
@Getter
@Setter
@NoArgsConstructor
public class Vaccination {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private Long memberId;

    @NotBlank
    private String vaccineName;

    @Positive
    private Integer doseNumber;

    private LocalDate dueDate;

    private LocalDate dateGiven;

    private String provider;

    @Column(length = 2000)
    private String notes;

    /** Email a reminder 7 days before and on the due date. */
    private boolean remindersEnabled = true;

    public String getStatus() {
        if (dateGiven != null) return "COMPLETED";
        if (dueDate != null && dueDate.isBefore(LocalDate.now())) return "OVERDUE";
        return "DUE";
    }
}
