package com.familyhealth.chat;

import com.anthropic.core.JsonValue;
import com.anthropic.models.messages.Tool;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Read-only tools Claude can call to look up family health data.
 * Every call is scoped to one account: list_family_members only returns that account's members,
 * and every other tool rejects a member_id that doesn't belong to it.
 */
@Component
public class FamilyHealthTools {

    private final RestClient members;
    private final RestClient records;
    private final ObjectMapper objectMapper;

    public FamilyHealthTools(RestClient.Builder loadBalancedBuilder, ObjectMapper objectMapper) {
        this.members = loadBalancedBuilder.clone().baseUrl("http://member-service").build();
        this.records = loadBalancedBuilder.clone().baseUrl("http://health-record-service").build();
        this.objectMapper = objectMapper;
    }

    public List<Tool> definitions() {
        return List.of(
                tool("list_family_members",
                        "List every family member with id, name, relationship, date of birth, gender, blood type, "
                                + "allergies and notes. Call this first to resolve a person's name to a member_id.",
                        Map.of()),
                tool("get_latest_metrics",
                        "Latest reading of every tracked health metric for one family member "
                                + "(weight, height, blood pressure, blood glucose, heart rate, sleep, steps, temperature).",
                        Map.of("member_id", intProp("The family member's id"))),
                tool("list_metric_history",
                        "Readings of one health metric for one family member, most recent first. Each reading has "
                                + "value, value2 (diastolic, for BLOOD_PRESSURE only), unit, measuredAt, and source "
                                + "(MANUAL, WEARABLE or IMPORT) with deviceName.",
                        Map.of("member_id", intProp("The family member's id"),
                               "type", Map.of("type", "string",
                                       "enum", List.of("WEIGHT", "HEIGHT", "BLOOD_PRESSURE", "BLOOD_GLUCOSE",
                                               "HEART_RATE", "SLEEP", "STEPS", "TEMPERATURE"),
                                       "description", "Metric type"),
                               "days", intProp("Only readings from the last N days (1-365)"))),
                tool("list_medications",
                        "List medications for one family member, newest first. 'active' tells whether it is "
                                + "currently being taken; reminderTimes are daily email reminder times.",
                        Map.of("member_id", intProp("The family member's id"),
                               "active_only", boolProp("true to return only medications currently being taken"))),
                tool("list_appointments",
                        "List doctor appointments for one family member.",
                        Map.of("member_id", intProp("The family member's id"),
                               "upcoming_only", boolProp("true for future appointments only (soonest first), "
                                       + "false for full history (newest first)"))),
                tool("list_vaccinations",
                        "List vaccinations for one family member: completed doses (dateGiven set) and scheduled "
                                + "ones with a dueDate. status is COMPLETED, DUE or OVERDUE.",
                        Map.of("member_id", intProp("The family member's id"),
                               "pending_only", boolProp("true to return only doses not yet given")))
        );
    }

    /** Runs a tool for the given account and returns its JSON result. Throws ToolException on bad input or errors. */
    public String execute(String name, JsonNode input, long accountId) {
        try {
            if (name.equals("list_family_members")) return listMembers(accountId);
            long memberId = requireLong(input, "member_id");
            requireOwnMember(memberId, accountId);
            return switch (name) {
                case "get_latest_metrics" -> records.get()
                        .uri(u -> u.path("/api/vitals/latest").queryParam("memberId", memberId).build())
                        .retrieve().body(String.class);
                case "list_metric_history" -> records.get()
                        .uri(u -> u.path("/api/vitals")
                                .queryParam("memberId", memberId)
                                .queryParam("type", input.path("type").asText())
                                .queryParam("days", Math.min(Math.max(input.path("days").asInt(30), 1), 365))
                                .queryParam("limit", 400)
                                .build())
                        .retrieve().body(String.class);
                case "list_medications" -> records.get()
                        .uri(u -> u.path("/api/medications")
                                .queryParam("memberId", memberId)
                                .queryParam("activeOnly", input.path("active_only").asBoolean(false))
                                .build())
                        .retrieve().body(String.class);
                case "list_appointments" -> records.get()
                        .uri(u -> u.path("/api/appointments")
                                .queryParam("memberId", memberId)
                                .queryParam("upcomingOnly", input.path("upcoming_only").asBoolean(false))
                                .build())
                        .retrieve().body(String.class);
                case "list_vaccinations" -> records.get()
                        .uri(u -> u.path("/api/vaccinations")
                                .queryParam("memberId", memberId)
                                .queryParam("pendingOnly", input.path("pending_only").asBoolean(false))
                                .build())
                        .retrieve().body(String.class);
                default -> throw new ToolException("Unknown tool: " + name);
            };
        } catch (RestClientResponseException e) {
            throw new ToolException("Upstream service returned " + e.getStatusCode() + ": " + e.getResponseBodyAsString());
        } catch (IllegalStateException e) {
            // e.g. "No instances available for member-service" from the load balancer
            throw new ToolException("Service unavailable: " + e.getMessage());
        }
    }

    private String listMembers(long accountId) {
        return members.get().uri(u -> u.path("/api/members").queryParam("accountId", accountId).build())
                .retrieve().body(String.class);
    }

    private void requireOwnMember(long memberId, long accountId) {
        Set<Long> ids = new HashSet<>();
        try {
            objectMapper.readTree(listMembers(accountId)).forEach(m -> ids.add(m.path("id").asLong()));
        } catch (Exception e) {
            throw new ToolException("Could not load family members");
        }
        if (!ids.contains(memberId)) {
            throw new ToolException("No family member with id " + memberId + ". Use list_family_members to get valid ids.");
        }
    }

    private static long requireLong(JsonNode input, String field) {
        JsonNode node = input.get(field);
        if (node == null || !node.canConvertToLong()) {
            throw new ToolException("Missing or invalid '" + field + "'");
        }
        return node.asLong();
    }

    private static Tool tool(String name, String description, Map<String, Object> properties) {
        Tool.InputSchema.Properties.Builder props = Tool.InputSchema.Properties.builder();
        properties.forEach((k, v) -> props.putAdditionalProperty(k, JsonValue.from(v)));
        return Tool.builder()
                .name(name)
                .description(description)
                .strict(true)
                .inputSchema(Tool.InputSchema.builder()
                        .properties(props.build())
                        .required(List.copyOf(properties.keySet()))
                        .putAdditionalProperty("additionalProperties", JsonValue.from(false))
                        .build())
                .build();
    }

    private static Map<String, Object> intProp(String description) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "integer");
        m.put("description", description);
        return m;
    }

    private static Map<String, Object> boolProp(String description) {
        return Map.of("type", "boolean", "description", description);
    }

    public static class ToolException extends RuntimeException {
        public ToolException(String message) {
            super(message);
        }
    }
}
