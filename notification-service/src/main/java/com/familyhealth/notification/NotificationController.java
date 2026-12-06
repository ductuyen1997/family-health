package com.familyhealth.notification;

import com.familyhealth.security.InternalCaller;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Internal API used by web-app's Settings page. */
@RestController
@RequestMapping("/api/notifications")
class NotificationController {

    private final SentNotificationRepository sentLog;
    private final ServiceClients clients;
    private final EmailSender emailSender;
    private final InternalCaller caller;

    NotificationController(SentNotificationRepository sentLog, ServiceClients clients, EmailSender emailSender,
                           InternalCaller caller) {
        this.caller = caller;
        this.sentLog = sentLog;
        this.clients = clients;
        this.emailSender = emailSender;
    }

    @GetMapping
    List<SentNotification> recent(@RequestParam Long accountId) {
        caller.requireAccount(accountId);
        return sentLog.findTop50ByAccountIdOrderBySentAtDesc(accountId);
    }

    @PostMapping("/test")
    Map<String, String> sendTest(@RequestParam Long accountId) {
        caller.requireAccount(accountId);
        Dtos.User user = clients.user(accountId);
        emailSender.send(user.email(), user.fullName(), "Test email",
                "Email reminders are working. You'll get reminders for medications, appointments (24 hours before) "
                        + "and vaccines (7 days before and on the due date).");
        return Map.of("sentTo", user.email());
    }
}
