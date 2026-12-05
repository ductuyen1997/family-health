package com.familyhealth.web.controller;

import com.familyhealth.web.client.Metric;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImportControllerTest {

    private static MockMultipartFile csv(String content) {
        return new MockMultipartFile("file", "data.csv", "text/csv", content.getBytes());
    }

    @Test
    void parsesAllDateFormatsAndDefaults() throws Exception {
        List<Metric> rows = ImportController.parse(csv("""
                measured_at,type,value,value2,unit,device
                2026-12-01 07:30,WEIGHT,72.4,,kg,Withings
                2026-12-01T07:32,blood_pressure,121,79,,Omron
                2026-12-01,STEPS,9342
                """), 3L);
        assertThat(rows).hasSize(3);
        assertThat(rows.get(0).getMeasuredAt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 7, 30));
        assertThat(rows.get(0).getDeviceName()).isEqualTo("Withings");
        assertThat(rows.get(1).getType()).isEqualTo("BLOOD_PRESSURE");
        assertThat(rows.get(1).getValue2()).isEqualTo(79.0);
        assertThat(rows.get(1).getUnit()).isEqualTo("mmHg");
        assertThat(rows.get(2).getMeasuredAt()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
        assertThat(rows).allSatisfy(m -> {
            assertThat(m.getMemberId()).isEqualTo(3L);
            assertThat(m.getSource()).isEqualTo("IMPORT");
        });
    }

    @Test
    void reportsLineNumberOfBadRow() {
        assertThatThrownBy(() -> ImportController.parse(csv("""
                measured_at,type,value
                2026-12-01,STEPS,100
                2026-12-02,STEPS,abc
                """), 1L))
                .isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("Line 3");
    }

    @Test
    void bloodPressureNeedsDiastolic() {
        assertThatThrownBy(() -> ImportController.parse(csv("2026-12-01,BLOOD_PRESSURE,120\n"), 1L))
                .hasMessageContaining("value2");
    }

    @Test
    void unknownTypeRejected() {
        assertThatThrownBy(() -> ImportController.parse(csv("2026-12-01,CHOLESTEROL,180\n"), 1L))
                .hasMessageContaining("Unknown metric type");
    }
}
