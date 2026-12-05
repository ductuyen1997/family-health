package com.familyhealth.member;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Internal API (called by web-app, ai-chat-service, notification-service).
 * Callers are responsible for passing the logged-in user's accountId.
 */
@RestController
@RequestMapping("/api/members")
public class FamilyMemberController {

    private final FamilyMemberRepository repository;

    public FamilyMemberController(FamilyMemberRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<FamilyMember> list(@RequestParam Long accountId) {
        return repository.findByAccountIdOrderByIdAsc(accountId);
    }

    @GetMapping("/{id}")
    public FamilyMember get(@PathVariable Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member " + id + " not found"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FamilyMember create(@Valid @RequestBody FamilyMember member) {
        member.setId(null);
        return repository.save(member);
    }

    @PutMapping("/{id}")
    public FamilyMember update(@PathVariable Long id, @Valid @RequestBody FamilyMember member) {
        FamilyMember existing = get(id);
        member.setId(id);
        member.setAccountId(existing.getAccountId()); // ownership can't be changed
        return repository.save(member);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        get(id);
        repository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
