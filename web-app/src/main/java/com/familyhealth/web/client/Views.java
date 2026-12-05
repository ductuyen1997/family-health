package com.familyhealth.web.client;

import java.time.Instant;
import java.util.List;

/** Small read-only responses from other services. */
public final class Views {
    private Views() {}

    public record User(Long id, String email, String fullName, boolean notifyByEmail, boolean hasDeviceToken) {}

    public record SentNotification(Long id, String kind, Long memberId, String recipient, String subject, Instant sentAt) {}

    public record ChatReply(String conversationId, String reply, List<String> toolsUsed) {}
}
