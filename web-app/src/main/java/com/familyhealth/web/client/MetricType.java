package com.familyhealth.web.client;

import java.util.Arrays;

/** Mirrors health-record-service's MetricType for labels, units and form options. */
public enum MetricType {
    WEIGHT("Weight", "kg", "⚖️", 0.1),
    HEIGHT("Height", "cm", "📏", 0.1),
    BLOOD_PRESSURE("Blood pressure", "mmHg", "🩺", 1),
    BLOOD_GLUCOSE("Blood glucose", "mg/dL", "🩸", 1),
    HEART_RATE("Heart rate", "bpm", "❤️", 1),
    SLEEP("Sleep", "hours", "😴", 0.1),
    STEPS("Steps", "steps", "👟", 1),
    TEMPERATURE("Temperature", "°C", "🌡️", 0.1);

    private final String label;
    private final String unit;
    private final String icon;
    private final double step;

    MetricType(String label, String unit, String icon, double step) {
        this.label = label;
        this.unit = unit;
        this.icon = icon;
        this.step = step;
    }

    public String getLabel() { return label; }
    public String getUnit() { return unit; }
    public String getIcon() { return icon; }
    public double getStep() { return step; }
    public String getName() { return name(); }

    public static MetricType parse(String value) {
        String normalized = value.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return Arrays.stream(values()).filter(t -> t.name().equals(normalized)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown metric type '" + value + "'"));
    }
}
