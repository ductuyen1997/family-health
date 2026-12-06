package com.familyhealth.web.controller;

import com.familyhealth.security.CallContext;
import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.BackendException;
import com.familyhealth.web.client.Member;
import com.familyhealth.web.client.Metric;
import com.familyhealth.web.client.MetricType;
import com.familyhealth.web.client.Views;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lets wearables, phone automations (e.g. iOS Shortcuts, Health Auto Export, Tasker) or scripts push
 * measurements. Authenticated with the device token from Settings: {@code Authorization: Bearer fh_...}.
 */
@RestController
@RequestMapping("/api/ingest")
public class IngestApiController {

    public record Measurement(String type, Double value, Double value2, String unit, LocalDateTime measuredAt) {}

    public record IngestRequest(Long memberId, String deviceName, List<Measurement> measurements) {}

    private final BackendClient backend;

    public IngestApiController(BackendClient backend) {
        this.backend = backend;
    }

    @PostMapping("/measurements")
    public ResponseEntity<Map<String, Object>> ingest(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                      @RequestBody IngestRequest request) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return error(HttpStatus.UNAUTHORIZED, "Missing 'Authorization: Bearer <device token>' header");
        }
        Views.User user;
        try {
            user = backend.resolveDeviceToken(authorization.substring(7).trim());
        } catch (BackendException e) {
            return error(HttpStatus.UNAUTHORIZED, "Invalid device token");
        }
        // The device token identifies the account: backend calls below act for it
        return CallContext.asAccount(user.id(), () -> ingest(user, request));
    }

    private ResponseEntity<Map<String, Object>> ingest(Views.User user, IngestRequest request) {
        if (request.memberId() == null || request.measurements() == null || request.measurements().isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "memberId and a non-empty measurements list are required");
        }
        Member member;
        try {
            member = backend.member(request.memberId());
        } catch (BackendException e) {
            member = null;
        }
        if (member == null || member.getAccountId() == null || member.getAccountId() != user.id()) {
            return error(HttpStatus.NOT_FOUND, "No family member with id " + request.memberId() + " in this account");
        }

        List<Metric> metrics = new ArrayList<>();
        for (int i = 0; i < request.measurements().size(); i++) {
            Measurement m = request.measurements().get(i);
            MetricType type;
            try {
                type = MetricType.parse(m.type() == null ? "" : m.type());
            } catch (IllegalArgumentException e) {
                return error(HttpStatus.BAD_REQUEST, "Measurement #" + (i + 1) + ": " + e.getMessage());
            }
            Metric metric = new Metric();
            metric.setMemberId(member.getId());
            metric.setType(type.name());
            metric.setValue(m.value());
            metric.setValue2(m.value2());
            metric.setUnit(m.unit());
            metric.setMeasuredAt(m.measuredAt() == null ? LocalDateTime.now() : m.measuredAt());
            metric.setSource("WEARABLE");
            metric.setDeviceName(request.deviceName());
            metrics.add(metric);
        }
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("saved", backend.addMetrics(metrics)));
        } catch (BackendException e) {
            return error(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    private static ResponseEntity<Map<String, Object>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
