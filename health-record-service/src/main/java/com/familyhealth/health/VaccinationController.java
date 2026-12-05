package com.familyhealth.health;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/vaccinations")
public class VaccinationController {

    private final VaccinationRepository repository;

    public VaccinationController(VaccinationRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<Vaccination> list(@RequestParam Long memberId,
                                  @RequestParam(defaultValue = "false") boolean pendingOnly) {
        return repository.findByMemberIdOrderByDueDateAsc(memberId).stream()
                .filter(v -> !pendingOnly || v.getDateGiven() == null)
                .toList();
    }

    /** Not-yet-given doses with reminders on, due in [from, to] (used by notification-service). */
    @GetMapping("/due")
    public List<Vaccination> due(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return repository.findByDateGivenIsNullAndRemindersEnabledTrueAndDueDateBetween(from, to);
    }

    @GetMapping("/{id}")
    public Vaccination get(@PathVariable Long id) {
        return repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Vaccination create(@Valid @RequestBody Vaccination vaccination) {
        vaccination.setId(null);
        return repository.save(vaccination);
    }

    @PutMapping("/{id}")
    public Vaccination update(@PathVariable Long id, @Valid @RequestBody Vaccination vaccination) {
        Vaccination existing = get(id);
        vaccination.setId(id);
        vaccination.setMemberId(existing.getMemberId());
        return repository.save(vaccination);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
