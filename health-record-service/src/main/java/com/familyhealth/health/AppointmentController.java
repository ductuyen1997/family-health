package com.familyhealth.health;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/appointments")
public class AppointmentController {

    private final AppointmentRepository repository;
    private final MemberAccess access;

    public AppointmentController(AppointmentRepository repository, MemberAccess access) {
        this.repository = repository;
        this.access = access;
    }

    @GetMapping
    public List<Appointment> list(@RequestParam Long memberId,
                                  @RequestParam(defaultValue = "false") boolean upcomingOnly) {
        access.check(memberId);
        return upcomingOnly
                ? repository.findByMemberIdAndScheduledAtAfterOrderByScheduledAtAsc(memberId, LocalDateTime.now())
                : repository.findByMemberIdOrderByScheduledAtDesc(memberId);
    }

    /** Scheduled appointments with reminders on, in [from, to] (used by notification-service). */
    @GetMapping("/reminder-window")
    public List<Appointment> reminderWindow(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return repository.findByStatusAndRemindersEnabledTrueAndScheduledAtBetween("SCHEDULED", from, to);
    }

    @GetMapping("/{id}")
    public Appointment get(@PathVariable Long id) {
        Appointment found = repository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return access.owned(found, found.getMemberId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Appointment create(@Valid @RequestBody Appointment appointment) {
        access.check(appointment.getMemberId());
        appointment.setId(null);
        return repository.save(appointment);
    }

    @PutMapping("/{id}")
    public Appointment update(@PathVariable Long id, @Valid @RequestBody Appointment appointment) {
        Appointment existing = get(id);
        appointment.setId(id);
        appointment.setMemberId(existing.getMemberId());
        return repository.save(appointment);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        get(id); // 404 if missing or not the caller's
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
