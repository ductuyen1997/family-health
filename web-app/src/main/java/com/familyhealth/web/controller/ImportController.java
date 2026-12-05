package com.familyhealth.web.controller;

import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.BackendException;
import com.familyhealth.web.client.Metric;
import com.familyhealth.web.client.MetricType;
import com.familyhealth.web.security.AccountPrincipal;
import com.familyhealth.web.security.FamilyAccess;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/** CSV import of health metrics, e.g. exported from a wearable's app or a spreadsheet. */
@Controller
public class ImportController {

    static final String HEADER = "measured_at,type,value,value2,unit,device";
    private static final int MAX_ROWS = 5000;

    private final BackendClient backend;
    private final FamilyAccess access;

    public ImportController(BackendClient backend, FamilyAccess access) {
        this.backend = backend;
        this.access = access;
    }

    @GetMapping("/import")
    public String page(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        model.addAttribute("members", backend.members(user.id()));
        model.addAttribute("metricTypes", MetricType.values());
        model.addAttribute("header", HEADER);
        return "import";
    }

    @PostMapping("/import")
    public String importCsv(@AuthenticationPrincipal AccountPrincipal user, @RequestParam long memberId,
                            @RequestParam("file") MultipartFile file, RedirectAttributes redirect) {
        access.member(user, memberId);
        try {
            List<Metric> metrics = parse(file, memberId);
            if (metrics.isEmpty()) throw new IllegalArgumentException("The file has no data rows.");
            int saved = backend.addMetrics(metrics);
            redirect.addFlashAttribute("success", "Imported " + saved + " readings.");
        } catch (IllegalArgumentException | BackendException e) {
            redirect.addFlashAttribute("error", "Import failed, nothing was saved. " + e.getMessage());
        } catch (IOException e) {
            redirect.addFlashAttribute("error", "Could not read the file.");
        }
        return "redirect:/import";
    }

    /** Parses CSV with the {@link #HEADER} columns. value2 (diastolic), unit and device are optional. */
    static List<Metric> parse(MultipartFile file, long memberId) throws IOException {
        List<Metric> metrics = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            int lineNo = 0;
            while ((line = reader.readLine()) != null) {
                lineNo++;
                if (line.isBlank() || (lineNo == 1 && line.toLowerCase().startsWith("measured_at"))) continue;
                if (metrics.size() >= MAX_ROWS) throw new IllegalArgumentException("Maximum " + MAX_ROWS + " rows per file.");
                String[] cols = line.split(",", -1);
                if (cols.length < 3) throw new IllegalArgumentException("Line " + lineNo + ": expected at least measured_at,type,value");
                try {
                    Metric m = new Metric();
                    m.setMemberId(memberId);
                    m.setMeasuredAt(parseDateTime(cols[0].trim()));
                    MetricType type = MetricType.parse(cols[1]);
                    m.setType(type.name());
                    m.setValue(Double.parseDouble(cols[2].trim()));
                    if (cols.length > 3 && !cols[3].isBlank()) m.setValue2(Double.parseDouble(cols[3].trim()));
                    m.setUnit(cols.length > 4 && !cols[4].isBlank() ? cols[4].trim() : type.getUnit());
                    if (cols.length > 5 && !cols[5].isBlank()) m.setDeviceName(cols[5].trim());
                    m.setSource("IMPORT");
                    if (type == MetricType.BLOOD_PRESSURE && m.getValue2() == null) {
                        throw new IllegalArgumentException("blood pressure needs value2 (diastolic)");
                    }
                    metrics.add(m);
                } catch (NumberFormatException | DateTimeParseException e) {
                    throw new IllegalArgumentException("Line " + lineNo + ": " + e.getMessage());
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("Line " + lineNo + ": " + e.getMessage());
                }
            }
        }
        return metrics;
    }

    /** Accepts "2026-12-04T08:00", "2026-12-04 08:00" or a date "2026-12-04" (midnight). */
    private static LocalDateTime parseDateTime(String value) {
        if (value.length() == 10) return LocalDate.parse(value).atStartOfDay();
        return LocalDateTime.parse(value.replace(' ', 'T'));
    }
}
