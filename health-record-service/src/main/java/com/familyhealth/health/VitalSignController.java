package com.familyhealth.health;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/vitals")
public class VitalSignController {

    private final VitalSignRepository repository;
    private final MemberAccess access;
    private final Validator validator;

    public VitalSignController(VitalSignRepository repository, Validator validator, MemberAccess access) {
        this.repository = repository;
        this.access = access;
        this.validator = validator;
    }

    /** Most recent readings first. Optional filters: type, days (only the last N days). */
    @GetMapping
    public List<VitalSign> list(@RequestParam Long memberId,
                                @RequestParam(required = false) String type,
                                @RequestParam(required = false) Integer days,
                                @RequestParam(defaultValue = "100") int limit) {
        access.check(memberId);
        PageRequest page = PageRequest.of(0, Math.min(Math.max(limit, 1), 1000));
        if (type == null || type.isBlank() || "ALL".equalsIgnoreCase(type)) {
            return repository.findByMemberIdOrderByMeasuredAtDesc(memberId, page);
        }
        MetricType metric = parseType(type);
        return days == null
                ? repository.findByMemberIdAndTypeOrderByMeasuredAtDesc(memberId, metric, page)
                : repository.findByMemberIdAndTypeAndMeasuredAtAfterOrderByMeasuredAtDesc(
                        memberId, metric, LocalDateTime.now().minusDays(days), page);
    }

    /** Latest reading of each metric type for a member. */
    @GetMapping("/latest")
    public List<VitalSign> latest(@RequestParam Long memberId) {
        access.check(memberId);
        return Arrays.stream(MetricType.values())
                .map(t -> repository.findFirstByMemberIdAndTypeOrderByMeasuredAtDesc(memberId, t))
                .flatMap(Optional::stream)
                .toList();
    }

    @GetMapping("/{id}")
    public VitalSign get(@PathVariable Long id) {
        VitalSign found = repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return access.owned(found, found.getMemberId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VitalSign create(@Valid @RequestBody VitalSign vitalSign) {
        access.check(vitalSign.getMemberId());
        return repository.save(prepare(vitalSign));
    }

    /** Bulk insert for wearable sync and CSV import. All-or-nothing. */
    @PostMapping("/batch")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Integer> createBatch(@RequestBody List<VitalSign> vitalSigns) {
        if (vitalSigns.size() > 5000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Max 5000 readings per batch");
        access.checkAll(vitalSigns.stream().map(VitalSign::getMemberId).toList());
        for (int i = 0; i < vitalSigns.size(); i++) {
            Set<ConstraintViolation<VitalSign>> violations = validator.validate(vitalSigns.get(i));
            if (!violations.isEmpty()) {
                String msg = violations.stream().map(v -> v.getPropertyPath() + " " + v.getMessage())
                        .collect(Collectors.joining(", "));
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reading #" + (i + 1) + ": " + msg);
            }
        }
        repository.saveAll(vitalSigns.stream().map(this::prepare).toList());
        return Map.of("saved", vitalSigns.size());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        get(id); // 404 if missing or not the caller's
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }

    private VitalSign prepare(VitalSign v) {
        v.setId(null);
        if (v.getType() == MetricType.BLOOD_PRESSURE && v.getValue2() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Blood pressure needs value (systolic) and value2 (diastolic)");
        }
        if (v.getType() != MetricType.BLOOD_PRESSURE) v.setValue2(null);
        if (v.getUnit() == null || v.getUnit().isBlank()) v.setUnit(v.getType().getDefaultUnit());
        if (v.getSource() == null) v.setSource(VitalSign.Source.MANUAL);
        return v;
    }

    private static MetricType parseType(String type) {
        try {
            return MetricType.parse(type);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unknown type '" + type + "'. Valid: " + Arrays.toString(MetricType.values()));
        }
    }
}
