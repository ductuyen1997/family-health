package com.familyhealth.web.client;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
public class Medication {
    private Long id;
    private Long memberId;
    private String name;
    private String dosage;
    private String frequency;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
    private String prescribedBy;
    private String notes;
    private boolean remindersEnabled;
    private String reminderTimes;
    /** Computed by health-record-service. */
    private boolean active;
}
