package com.familyhealth.web.controller;

import com.familyhealth.web.client.*;
import com.familyhealth.web.security.AccountPrincipal;
import com.familyhealth.web.security.FamilyAccess;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

/**
 * List + add/edit form + delete pages for medications, appointments and vaccinations.
 * Each page shows the member's records with a form; "?edit={id}" loads a record into the form.
 */
public final class RecordControllers {
    private RecordControllers() {}

    @Controller
    @RequestMapping("/members/{memberId}/medications")
    public static class Medications {
        private final BackendClient backend;
        private final FamilyAccess access;

        public Medications(BackendClient backend, FamilyAccess access) {
            this.backend = backend;
            this.access = access;
        }

        @GetMapping
        public String page(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                           @RequestParam(required = false) Long edit, Model model) {
            Member member = access.member(user, memberId);
            Medication form = new Medication();
            if (edit != null) {
                form = backend.medication(edit);
                access.requireRecord(user, memberId, form.getMemberId());
            } else {
                form.setStartDate(LocalDate.now());
            }
            model.addAttribute("member", member);
            model.addAttribute("items", backend.medications(memberId));
            if (!model.containsAttribute("form")) model.addAttribute("form", form); // keep input after a failed save
            model.addAttribute("tab", "medications");
            return "medications";
        }

        @PostMapping
        public String save(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                           @ModelAttribute Medication form, RedirectAttributes redirect) {
            if (form.getId() != null) access.requireRecord(user, memberId, backend.medication(form.getId()).getMemberId());
            else access.member(user, memberId);
            form.setMemberId(memberId);
            return saveAndRedirect(() -> backend.saveMedication(form), form, "Medication saved.",
                    "/members/" + memberId + "/medications", form.getId(), redirect);
        }

        @PostMapping("/{id}/delete")
        public String delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                             @PathVariable long id, RedirectAttributes redirect) {
            access.requireRecord(user, memberId, backend.medication(id).getMemberId());
            backend.deleteMedication(id);
            redirect.addFlashAttribute("success", "Medication deleted.");
            return "redirect:/members/" + memberId + "/medications";
        }
    }

    @Controller
    @RequestMapping("/members/{memberId}/appointments")
    public static class Appointments {
        private final BackendClient backend;
        private final FamilyAccess access;

        public Appointments(BackendClient backend, FamilyAccess access) {
            this.backend = backend;
            this.access = access;
        }

        @GetMapping
        public String page(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                           @RequestParam(required = false) Long edit, Model model) {
            Member member = access.member(user, memberId);
            Appointment form = new Appointment();
            if (edit != null) {
                form = backend.appointment(edit);
                access.requireRecord(user, memberId, form.getMemberId());
            }
            model.addAttribute("member", member);
            model.addAttribute("items", backend.appointments(memberId, false));
            if (!model.containsAttribute("form")) model.addAttribute("form", form); // keep input after a failed save
            model.addAttribute("tab", "appointments");
            return "appointments";
        }

        @PostMapping
        public String save(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                           @ModelAttribute Appointment form, RedirectAttributes redirect) {
            if (form.getId() != null) access.requireRecord(user, memberId, backend.appointment(form.getId()).getMemberId());
            else access.member(user, memberId);
            form.setMemberId(memberId);
            return saveAndRedirect(() -> backend.saveAppointment(form), form, "Appointment saved.",
                    "/members/" + memberId + "/appointments", form.getId(), redirect);
        }

        @PostMapping("/{id}/delete")
        public String delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                             @PathVariable long id, RedirectAttributes redirect) {
            access.requireRecord(user, memberId, backend.appointment(id).getMemberId());
            backend.deleteAppointment(id);
            redirect.addFlashAttribute("success", "Appointment deleted.");
            return "redirect:/members/" + memberId + "/appointments";
        }
    }

    @Controller
    @RequestMapping("/members/{memberId}/vaccinations")
    public static class Vaccinations {
        private final BackendClient backend;
        private final FamilyAccess access;

        public Vaccinations(BackendClient backend, FamilyAccess access) {
            this.backend = backend;
            this.access = access;
        }

        @GetMapping
        public String page(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                           @RequestParam(required = false) Long edit, Model model) {
            Member member = access.member(user, memberId);
            Vaccination form = new Vaccination();
            if (edit != null) {
                form = backend.vaccination(edit);
                access.requireRecord(user, memberId, form.getMemberId());
            }
            model.addAttribute("member", member);
            model.addAttribute("items", backend.vaccinations(memberId, false));
            if (!model.containsAttribute("form")) model.addAttribute("form", form); // keep input after a failed save
            model.addAttribute("tab", "vaccinations");
            return "vaccinations";
        }

        @PostMapping
        public String save(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                           @ModelAttribute Vaccination form, RedirectAttributes redirect) {
            if (form.getId() != null) access.requireRecord(user, memberId, backend.vaccination(form.getId()).getMemberId());
            else access.member(user, memberId);
            form.setMemberId(memberId);
            return saveAndRedirect(() -> backend.saveVaccination(form), form, "Vaccination saved.",
                    "/members/" + memberId + "/vaccinations", form.getId(), redirect);
        }

        @PostMapping("/{id}/given")
        public String markGiven(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                                @PathVariable long id, RedirectAttributes redirect) {
            Vaccination v = backend.vaccination(id);
            access.requireRecord(user, memberId, v.getMemberId());
            v.setDateGiven(LocalDate.now());
            backend.saveVaccination(v);
            redirect.addFlashAttribute("success", v.getVaccineName() + " marked as given today.");
            return "redirect:/members/" + memberId + "/vaccinations";
        }

        @PostMapping("/{id}/delete")
        public String delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                             @PathVariable long id, RedirectAttributes redirect) {
            access.requireRecord(user, memberId, backend.vaccination(id).getMemberId());
            backend.deleteVaccination(id);
            redirect.addFlashAttribute("success", "Vaccination deleted.");
            return "redirect:/members/" + memberId + "/vaccinations";
        }
    }

    static String saveAndRedirect(Runnable save, Object form, String successMessage, String page, Long editingId,
                                  RedirectAttributes redirect) {
        try {
            save.run();
            redirect.addFlashAttribute("success", successMessage);
            return "redirect:" + page;
        } catch (BackendException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            redirect.addFlashAttribute("form", form);
            return "redirect:" + page + (editingId == null ? "" : "?edit=" + editingId);
        }
    }
}
