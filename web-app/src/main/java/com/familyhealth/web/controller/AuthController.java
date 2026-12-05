package com.familyhealth.web.controller;

import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.BackendException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final BackendClient backend;

    public AuthController(BackendClient backend) {
        this.backend = backend;
    }

    @Data
    public static class RegisterForm {
        @NotBlank @Size(max = 100) private String fullName;
        @NotBlank @Email private String email;
        @NotBlank @Size(min = 8, max = 100, message = "must be at least 8 characters") private String password;
        @NotBlank private String confirmPassword;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult result,
                           RedirectAttributes redirect) {
        if (!result.hasFieldErrors("confirmPassword") && !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "Passwords don't match");
        }
        if (result.hasErrors()) return "register";
        try {
            backend.register(form.getEmail(), form.getPassword(), form.getFullName());
        } catch (BackendException e) {
            if (e.getStatus().value() == 409) {
                result.rejectValue("email", "taken", "An account with this email already exists");
            } else {
                result.reject("failed", e.getMessage());
            }
            return "register";
        }
        redirect.addFlashAttribute("success", "Account created. Please sign in.");
        return "redirect:/login";
    }
}
