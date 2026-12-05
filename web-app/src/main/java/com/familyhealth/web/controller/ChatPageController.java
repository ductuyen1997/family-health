package com.familyhealth.web.controller;

import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.BackendException;
import com.familyhealth.web.client.Views;
import com.familyhealth.web.security.AccountPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Controller
public class ChatPageController {

    private final BackendClient backend;

    public ChatPageController(BackendClient backend) {
        this.backend = backend;
    }

    public record ChatMessage(String conversationId, @NotBlank @Size(max = 8000) String message) {}

    @GetMapping("/chat")
    public String page() {
        return "chat";
    }

    @PostMapping("/chat/send")
    @ResponseBody
    public ResponseEntity<?> send(@AuthenticationPrincipal AccountPrincipal user, @Valid @RequestBody ChatMessage request) {
        try {
            Views.ChatReply reply = backend.chat(user.id(), request.conversationId(), request.message());
            return ResponseEntity.ok(reply);
        } catch (BackendException e) {
            HttpStatus status = e.getStatus().value() == 429 ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_GATEWAY;
            return ResponseEntity.status(status).body(Map.of("detail", e.getMessage()));
        }
    }

    @PostMapping("/chat/reset")
    @ResponseBody
    public ResponseEntity<Void> reset(@AuthenticationPrincipal AccountPrincipal user, @RequestParam String conversationId) {
        backend.resetChat(user.id(), conversationId);
        return ResponseEntity.noContent().build();
    }
}
