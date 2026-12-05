package com.familyhealth.web.controller;

import com.familyhealth.web.client.BackendException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/** Shows a friendly page when a backend service fails while rendering a page. */
@ControllerAdvice(assignableTypes = {DashboardController.class, MemberController.class, MetricController.class,
        RecordControllers.Medications.class, RecordControllers.Appointments.class, RecordControllers.Vaccinations.class,
        ImportController.class, SettingsController.class})
public class ErrorAdvice {

    private static final Logger log = LoggerFactory.getLogger(ErrorAdvice.class);

    @ExceptionHandler(BackendException.class)
    @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public String backendError(BackendException e, Model model) {
        log.warn("Backend call failed: {} {}", e.getStatus(), e.getMessage());
        model.addAttribute("message", e.getMessage());
        return "backend-error";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String badRequest(IllegalArgumentException e, Model model) {
        model.addAttribute("message", e.getMessage());
        return "backend-error";
    }
}
