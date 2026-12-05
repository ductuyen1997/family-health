package com.familyhealth.chat;

import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.RateLimitException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/chat")
/** Internal API: called by web-app, which supplies the logged-in user's accountId. */
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    public record ChatRequest(@NotNull Long accountId, String conversationId, @NotBlank @Size(max = 8000) String message) {}

    @PostMapping
    public ChatService.ChatResult chat(@Valid @RequestBody ChatRequest request) {
        return chatService.chat(request.accountId(), request.conversationId(), request.message());
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> reset(@PathVariable String conversationId, @RequestParam Long accountId) {
        chatService.reset(accountId, conversationId);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(RateLimitException.class)
    public ProblemDetail rateLimited(RateLimitException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, "AI service is busy, please retry shortly.");
    }

    @ExceptionHandler(AnthropicException.class)
    public ProblemDetail aiError(AnthropicException e) {
        log.error("Claude API call failed", e);
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, "AI service error: " + e.getMessage());
    }
}
