package com.familyhealth.web.security;

import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.BackendException;
import com.familyhealth.web.client.Member;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Ownership checks for ids that come from a request. The backend services also enforce ownership from the
 * internal JWT; checking here first keeps the web responses consistent (404) and avoids partial changes.
 */
@Component
public class FamilyAccess {

    private final BackendClient backend;

    public FamilyAccess(BackendClient backend) {
        this.backend = backend;
    }

    /** Returns the member if it belongs to the account, otherwise 404 (not 403, to avoid leaking ids). */
    public Member member(AccountPrincipal user, long memberId) {
        Member member;
        try {
            member = backend.member(memberId);
        } catch (BackendException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (member.getAccountId() == null || member.getAccountId() != user.id()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return member;
    }

    /** Checks that a record (medication, appointment...) belongs to the given member of this account. */
    public void requireRecord(AccountPrincipal user, long memberId, Long recordMemberId) {
        member(user, memberId);
        if (recordMemberId == null || recordMemberId != memberId) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }
}
