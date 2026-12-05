package com.familyhealth.web.client;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
public class Vaccination {
    private Long id;
    private Long memberId;
    private String vaccineName;
    private Integer doseNumber;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dueDate;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateGiven;
    private String provider;
    private String notes;
    private boolean remindersEnabled = true;
    /** Computed by health-record-service: COMPLETED, DUE or OVERDUE. */
    private String status;
}
