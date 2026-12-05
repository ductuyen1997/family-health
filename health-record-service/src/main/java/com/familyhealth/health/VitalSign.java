package com.familyhealth.health;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** One measurement of a {@link MetricType}, entered manually, imported, or pushed by a wearable. */
@Entity
@Table(name = "vital_signs", indexes = @Index(columnList = "memberId,type,measuredAt"))
@Getter
@Setter
@NoArgsConstructor
public class VitalSign {

    public enum Source { MANUAL, WEARABLE, IMPORT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotNull
    private Long memberId;

    @NotNull
    @Enumerated(EnumType.STRING)
    private MetricType type;

    /** Main reading. For BLOOD_PRESSURE this is the systolic value. */
    @NotNull
    @PositiveOrZero
    @Column(name = "reading_value") // "value" is a reserved word in some databases
    private Double value;

    /** Secondary reading. For BLOOD_PRESSURE this is the diastolic value; unused otherwise. */
    @PositiveOrZero
    @Column(name = "reading_value2")
    private Double value2;

    private String unit;

    @NotNull
    private LocalDateTime measuredAt;

    @Enumerated(EnumType.STRING)
    private Source source = Source.MANUAL;

    /** e.g. "Apple Watch", "Fitbit Charge 6" */
    private String deviceName;

    private String notes;

    /** Human-readable reading, e.g. "120/80 mmHg" or "72 bpm". */
    public String getDisplay() {
        String main = format(value);
        if (type == MetricType.BLOOD_PRESSURE && value2 != null) main += "/" + format(value2);
        return unit == null || unit.isBlank() ? main : main + " " + unit;
    }

    private static String format(Double d) {
        if (d == null) return "";
        return d == Math.rint(d) ? String.valueOf(d.longValue()) : String.valueOf(Math.round(d * 10) / 10.0);
    }
}
