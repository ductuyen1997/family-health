package com.familyhealth.health;

import com.fasterxml.jackson.annotation.JsonCreator;

/** Health metrics that can be tracked over time. */
public enum MetricType {
    WEIGHT("Weight", "kg"),
    HEIGHT("Height", "cm"),
    BLOOD_PRESSURE("Blood pressure", "mmHg"),   // value = systolic, value2 = diastolic
    BLOOD_GLUCOSE("Blood glucose", "mg/dL"),
    HEART_RATE("Heart rate", "bpm"),
    SLEEP("Sleep", "hours"),
    STEPS("Steps", "steps"),
    TEMPERATURE("Temperature", "°C");

    private final String label;
    private final String defaultUnit;

    MetricType(String label, String defaultUnit) {
        this.label = label;
        this.defaultUnit = defaultUnit;
    }

    public String getLabel() {
        return label;
    }

    public String getDefaultUnit() {
        return defaultUnit;
    }

    /** Accepts "blood_pressure", "Blood-Pressure", etc. */
    @JsonCreator
    public static MetricType parse(String value) {
        return valueOf(value.trim().toUpperCase().replace('-', '_').replace(' ', '_'));
    }
}
