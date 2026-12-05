package com.familyhealth.web.controller;

import com.familyhealth.web.client.*;
import com.familyhealth.web.security.AccountPrincipal;
import com.familyhealth.web.security.FamilyAccess;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Controller
@RequestMapping("/members/{memberId}/metrics")
public class MetricController {

    private static final DateTimeFormatter CHART_LABEL = DateTimeFormatter.ofPattern("d MMM HH:mm");

    private final BackendClient backend;
    private final FamilyAccess access;

    public MetricController(BackendClient backend, FamilyAccess access) {
        this.backend = backend;
        this.access = access;
    }

    @GetMapping
    public String metrics(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                          @RequestParam(defaultValue = "WEIGHT") String type,
                          @RequestParam(defaultValue = "30") int days, Model model) {
        Member member = access.member(user, memberId);
        MetricType metricType = MetricType.parse(type);
        int range = Math.min(Math.max(days, 1), 3650);
        List<Metric> readings = backend.metrics(memberId, metricType, range);

        // Chart wants oldest -> newest
        List<Metric> chronological = new ArrayList<>(readings);
        Collections.reverse(chronological);
        Map<String, Object> chart = new LinkedHashMap<>();
        chart.put("labels", chronological.stream().map(m -> m.getMeasuredAt().format(CHART_LABEL)).toList());
        chart.put("values", chronological.stream().map(Metric::getValue).toList());
        if (metricType == MetricType.BLOOD_PRESSURE) {
            chart.put("values2", chronological.stream().map(Metric::getValue2).toList());
        }

        Metric form = new Metric();
        form.setType(metricType.name());
        form.setUnit(metricType.getUnit());
        form.setMeasuredAt(LocalDateTime.now().withSecond(0).withNano(0));

        model.addAttribute("member", member);
        model.addAttribute("type", metricType);
        model.addAttribute("metricTypes", MetricType.values());
        model.addAttribute("days", range);
        model.addAttribute("readings", readings);
        model.addAttribute("chart", chart);
        model.addAttribute("stats", stats(readings));
        model.addAttribute("form", form);
        model.addAttribute("tab", "metrics");
        return "metrics";
    }

    @PostMapping
    public String add(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                      @ModelAttribute Metric metric, RedirectAttributes redirect) {
        access.member(user, memberId);
        metric.setId(null);
        metric.setMemberId(memberId);
        metric.setSource("MANUAL");
        try {
            backend.addMetric(metric);
            redirect.addFlashAttribute("success", "Reading saved.");
        } catch (BackendException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/members/" + memberId + "/metrics?type=" + metric.getType();
    }

    @PostMapping("/{metricId}/delete")
    public String delete(@AuthenticationPrincipal AccountPrincipal user, @PathVariable long memberId,
                         @PathVariable long metricId, RedirectAttributes redirect) {
        Metric metric = backend.metric(metricId);
        access.requireRecord(user, memberId, metric.getMemberId());
        backend.deleteMetric(metricId);
        redirect.addFlashAttribute("success", "Reading deleted.");
        return "redirect:/members/" + memberId + "/metrics?type=" + metric.getType();
    }

    /** min / average / max of the main value, or null if there are no readings. */
    private static Map<String, Double> stats(List<Metric> readings) {
        DoubleSummaryStatistics s = readings.stream().map(Metric::getValue).filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue).summaryStatistics();
        if (s.getCount() == 0) return null;
        return Map.of("min", s.getMin(), "avg", Math.round(s.getAverage() * 10) / 10.0, "max", s.getMax());
    }
}
