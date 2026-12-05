package com.familyhealth.web.controller;

import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.BackendException;
import com.familyhealth.web.client.Views;
import com.familyhealth.web.security.AccountPrincipal;
import com.familyhealth.web.security.RemoteAuthenticationProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@Controller
public class SettingsController {

    private final BackendClient backend;

    public SettingsController(BackendClient backend) {
        this.backend = backend;
    }

    @GetMapping("/settings")
    public String settings(@AuthenticationPrincipal AccountPrincipal user, Model model, HttpServletRequest request) {
        model.addAttribute("account", backend.user(user.id()));
        List<Views.SentNotification> sent;
        try {
            sent = backend.sentNotifications(user.id());
        } catch (BackendException e) {
            sent = List.of();
            model.addAttribute("notificationsUnavailable", true);
        }
        model.addAttribute("sent", sent);
        model.addAttribute("members", backend.members(user.id()));
        model.addAttribute("ingestUrl", ServletUriComponentsBuilder.fromContextPath(request)
                .path("/api/ingest/measurements").toUriString());
        return "settings";
    }

    @PostMapping("/settings")
    public String save(@AuthenticationPrincipal AccountPrincipal user, @RequestParam String fullName,
                       @RequestParam(defaultValue = "false") boolean notifyByEmail, RedirectAttributes redirect) {
        try {
            Views.User updated = backend.updateSettings(user.id(), fullName, notifyByEmail);
            // Refresh the name shown in the header without logging out
            SecurityContextHolder.getContext().setAuthentication(RemoteAuthenticationProvider.authenticated(
                    new AccountPrincipal(updated.id(), updated.email(), updated.fullName())));
            redirect.addFlashAttribute("success", "Settings saved.");
        } catch (BackendException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/settings";
    }

    @PostMapping("/settings/test-email")
    public String testEmail(@AuthenticationPrincipal AccountPrincipal user, RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("success", "Test email sent to " + backend.sendTestEmail(user.id()) + ".");
        } catch (BackendException e) {
            redirect.addFlashAttribute("error", "Could not send the test email: " + e.getMessage()
                    + " Check the mail settings of notification-service.");
        }
        return "redirect:/settings";
    }

    @PostMapping("/settings/device-token")
    public String newToken(@AuthenticationPrincipal AccountPrincipal user, RedirectAttributes redirect) {
        redirect.addFlashAttribute("newToken", backend.newDeviceToken(user.id()));
        return "redirect:/settings#devices";
    }

    @PostMapping("/settings/device-token/revoke")
    public String revokeToken(@AuthenticationPrincipal AccountPrincipal user, RedirectAttributes redirect) {
        backend.revokeDeviceToken(user.id());
        redirect.addFlashAttribute("success", "Device token revoked. Devices using it can no longer send data.");
        return "redirect:/settings#devices";
    }
}
