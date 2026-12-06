package com.familyhealth.member;

import com.familyhealth.security.InternalCaller;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * Internal API (called by web-app, ai-chat-service, notification-service, health-record-service).
 * Requires an internal JWT; an account token only sees and changes that account's members.
 */
@RestController
@RequestMapping("/api/members")
public class FamilyMemberController {

    private final FamilyMemberRepository repository;
    private final InternalCaller caller;

    public FamilyMemberController(FamilyMemberRepository repository, InternalCaller caller) {
        this.repository = repository;
        this.caller = caller;
    }

    @GetMapping
    public List<FamilyMember> list(@RequestParam Long accountId) {
        caller.requireAccount(accountId);
        return repository.findByAccountIdOrderByIdAsc(accountId);
    }

    @GetMapping("/{id}")
    public FamilyMember get(@PathVariable Long id) {
        return repository.findById(id)
                .filter(m -> caller.canAccess(m.getAccountId())) // another account's member: 404, not 403
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member " + id + " not found"));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FamilyMember create(@Valid @RequestBody FamilyMember member) {
        member.setId(null);
        caller.accountId().ifPresent(member::setAccountId); // an account token can only create its own members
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
