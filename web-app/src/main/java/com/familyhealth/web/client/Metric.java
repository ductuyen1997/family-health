package com.familyhealth.web.client;

import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
public class Metric {
    private Long id;
    private Long memberId;
    private String type;
    private Double value;
    private Double value2;
    private String unit;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime measuredAt;
    private String source;
    private String deviceName;
    private String notes;
    /** Computed by health-record-service, e.g. "120/80 mmHg". */
    private String display;
}
