package com.familyhealth.health;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/medications")
public class MedicationController {

    private final MedicationRepository repository;

    public MedicationController(MedicationRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Medication> list(@RequestParam Long memberId,
                                 @RequestParam(defaultValue = "false") boolean activeOnly) {
        return repository.findByMemberIdOrderByStartDateDesc(memberId).stream()
                .filter(m -> !activeOnly || m.isActive())
                .toList();
    }

    /** Active medications that have email reminders switched on (used by notification-service). */
    @GetMapping("/with-reminders")
    public List<Medication> withReminders() {
        return repository.findByRemindersEnabledTrue().stream().filter(Medication::isActive).toList();
    }

    @GetMapping("/{id}")
    public Medication get(@PathVariable Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Medication create(@Valid @RequestBody Medication medication) {
        medication.setId(null);
        return repository.save(medication);
    }

    @PutMapping("/{id}")
    public Medication update(@PathVariable Long id, @Valid @RequestBody Medication medication) {
        Medication existing = get(id);
        medication.setId(id);
        medication.setMemberId(existing.getMemberId());
        return repository.save(medication);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
