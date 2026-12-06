package com.familyhealth.health;

import com.familyhealth.security.InternalCaller;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collection;
import java.util.HashSet;

/**
 * Records only know their memberId, so ownership is checked with member-service: it is called with the
 * caller's account token and answers 404 for a member of another account. Service tokens skip the check.
 */
@Component
public class MemberAccess {

    private final InternalCaller caller;
    private final RestClient members;

    public MemberAccess(InternalCaller caller, RestClient.Builder loadBalanced) {
        this.caller = caller;
        this.members = loadBalanced.clone().baseUrl("http://member-service").build();
    }

    /** 404 unless the caller is a service or acts for the account that owns {@code memberId}. */
    public void check(Long memberId) {
        if (caller.accountId().isEmpty()) return;
        if (memberId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "memberId is required");
        try {
            members.get().uri("/api/members/{id}", memberId).retrieve().toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Could not verify member " + memberId);
        } catch (IllegalStateException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "member-service is not available");
        }
    }

    public void checkAll(Collection<Long> memberIds) {
        new HashSet<>(memberIds).forEach(this::check);
    }

    /** Returns {@code record} after checking its member; use on records loaded by id. */
    public <T> T owned(T record, Long memberId) {
        check(memberId);
        return record;
    }
}
