package com.familyhealth.web.client;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
public class Appointment {
    private Long id;
    private Long memberId;
    private String doctorName;
    private String specialty;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime scheduledAt;
    private String location;
    private String status = "SCHEDULED";
    private String notes;
    private boolean remindersEnabled = true;
}
