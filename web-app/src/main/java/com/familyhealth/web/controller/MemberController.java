package com.familyhealth.web.controller;

import com.familyhealth.web.client.*;
import com.familyhealth.web.security.AccountPrincipal;
import com.familyhealth.web.security.FamilyAccess;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/members")
public class MemberController {

    private final BackendClient backend;
    private final FamilyAccess access;

    public MemberController(BackendClient backend, FamilyAccess access) {
        this.backend = backend;
        this.access = access;
    }

    @GetMapping("/new")
    public String newMember(Model model) {
        model.addAttribute("member", new Member());
        return "member-form";
    }

    @GetMapping("/{id}")
    public String overview(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id, Model model) {
        Member member = access.member(user, id);
        Map<String, Metric> latest = backend.latestMetrics(id).stream()
                .collect(Collectors.toMap(Metric::getType, Function.identity(), (a, b) -> a));
        model.addAttribute("member", member);
        model.addAttribute("latest", latest);
        model.addAttribute("metricTypes", MetricType.values());
        model.addAttribute("medications", backend.medications(id).stream().filter(Medication::isActive).toList());
        model.addAttribute("appointments", backend.appointments(id, true));
        model.addAttribute("vaccines", backend.vaccinations(id, true));
        model.addAttribute("tab", "overview");
        return "member";
    }

    @GetMapping("/{id}/edit")
    public String edit(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id, Model model) {
        model.addAttribute("member", access.member(user, id));
        return "member-form";
    }

    @PostMapping
    public String create(@AuthenticationPrincipal AccountPrincipal user, @ModelAttribute Member member,
                         Model model, RedirectAttributes redirect) {
        member.setId(null);
        member.setAccountId(user.id());
        return save(member, model, redirect);
    }

    @PostMapping("/{id}")
    public String update(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id,
                         @ModelAttribute Member member, Model model, RedirectAttributes redirect) {
        access.member(user, id);
        member.setId(id);
        member.setAccountId(user.id());
        return save(member, model, redirect);
    }

    @PostMapping("/{id}/delete")
    public String delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long id, RedirectAttributes redirect) {
        Member member = access.member(user, id);
        backend.deleteMember(id);
        redirect.addFlashAttribute("success", member.getFullName() + " and all their records were deleted.");
        return "redirect:/";
    }

    private String save(Member member, Model model, RedirectAttributes redirect) {
        try {
            Member saved = backend.saveMember(member);
            redirect.addFlashAttribute("success", "Saved " + saved.getFullName() + ".");
            return "redirect:/members/" + saved.getId();
        } catch (BackendException e) {
            model.addAttribute("member", member);
            model.addAttribute("error", e.getMessage());
            return "member-form";
        }
    }
}
