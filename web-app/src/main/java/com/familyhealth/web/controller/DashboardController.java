package com.familyhealth.web.controller;

import com.familyhealth.web.client.*;
import com.familyhealth.web.security.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    /** Metrics shown on each member card, in this order. */
    static final List<MetricType> CARD_METRICS = List.of(MetricType.WEIGHT, MetricType.BLOOD_PRESSURE,
            MetricType.HEART_RATE, MetricType.BLOOD_GLUCOSE, MetricType.SLEEP, MetricType.STEPS);

    public record MemberCard(Member member, Map<String, Metric> latest) {}

    public record Item<T>(Member member, T item) {}

    private final BackendClient backend;

    public DashboardController(BackendClient backend) {
        this.backend = backend;
    }

    @GetMapping("/")
    public String dashboard(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        List<Member> members = backend.members(user.id());
        List<MemberCard> cards = new ArrayList<>();
        List<Item<Appointment>> appointments = new ArrayList<>();
        List<Item<Vaccination>> vaccines = new ArrayList<>();
        List<Item<Medication>> medReminders = new ArrayList<>();
        LocalDateTime in30Days = LocalDateTime.now().plusDays(30);
        LocalDate in60Days = LocalDate.now().plusDays(60);

        for (Member m : members) {
            Map<String, Metric> latest = backend.latestMetrics(m.getId()).stream()
                    .collect(Collectors.toMap(Metric::getType, Function.identity(), (a, b) -> a));
            cards.add(new MemberCard(m, latest));
            backend.appointments(m.getId(), true).stream()
                    .filter(a -> "SCHEDULED".equals(a.getStatus()) && a.getScheduledAt().isBefore(in30Days))
                    .forEach(a -> appointments.add(new Item<>(m, a)));
            backend.vaccinations(m.getId(), true).stream()
                    .filter(v -> v.getDueDate() != null && v.getDueDate().isBefore(in60Days))
                    .forEach(v -> vaccines.add(new Item<>(m, v)));
            backend.medications(m.getId()).stream()
                    .filter(med -> med.isActive() && med.isRemindersEnabled())
                    .forEach(med -> medReminders.add(new Item<>(m, med)));
        }
        appointments.sort(Comparator.comparing(i -> i.item().getScheduledAt()));
        vaccines.sort(Comparator.comparing(i -> i.item().getDueDate()));

        model.addAttribute("cards", cards);
        model.addAttribute("cardMetrics", CARD_METRICS);
        model.addAttribute("appointments", appointments);
        model.addAttribute("vaccines", vaccines);
        model.addAttribute("medReminders", medReminders);
        return "dashboard";
    }
}
