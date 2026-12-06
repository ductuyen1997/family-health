package com.familyhealth.web.client;

import com.familyhealth.security.CallContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Calls the backend microservices (resolved through Eureka). Each call carries an internal JWT (see
 * common-security): an account token for the logged-in user, so the services reject other accounts' data
 * themselves. {@code FamilyAccess} still checks ownership first to give clean 404s.
 */
@Component
public class BackendClient {

    private final RestClient members;
    private final RestClient records;
    private final RestClient users;
    private final RestClient notifications;
    private final RestClient chat;
    private final ObjectMapper objectMapper;

    public BackendClient(RestClient.Builder lb, ObjectMapper objectMapper) {
        this.members = lb.clone().baseUrl("http://member-service").build();
        this.records = lb.clone().baseUrl("http://health-record-service").build();
        this.users = lb.clone().baseUrl("http://user-service").build();
        this.notifications = lb.clone().baseUrl("http://notification-service").build();
        this.chat = lb.clone().baseUrl("http://ai-chat-service").build();
        this.objectMapper = objectMapper;
    }

    // ---------- users ----------

    public Views.User register(String email, String password, String fullName) {
        return call(() -> CallContext.asService(() -> users.post().uri("/internal/users/register")
                .body(Map.of("email", email, "password", password, "fullName", fullName))
                .retrieve().body(Views.User.class)));
    }

    public Views.User authenticate(String email, String password) {
        return call(() -> CallContext.asService(() -> users.post().uri("/internal/users/authenticate")
                .body(Map.of("email", email, "password", password))
                .retrieve().body(Views.User.class)));
    }

    public Views.User user(long id) {
        return call(() -> users.get().uri("/internal/users/{id}", id).retrieve().body(Views.User.class));
    }

    public Views.User updateSettings(long id, String fullName, boolean notifyByEmail) {
        return call(() -> users.put().uri("/internal/users/{id}/settings", id)
                .body(Map.of("fullName", fullName, "notifyByEmail", notifyByEmail))
                .retrieve().body(Views.User.class));
    }

    public String newDeviceToken(long id) {
        return call(() -> users.post().uri("/internal/users/{id}/device-token", id)
                .retrieve().body(JsonNode.class)).path("token").asText();
    }

    public void revokeDeviceToken(long id) {
        call(() -> users.delete().uri("/internal/users/{id}/device-token", id).retrieve().toBodilessEntity());
    }

    public Views.User resolveDeviceToken(String token) {
        return call(() -> CallContext.asService(() -> users.post().uri("/internal/users/device-token/resolve")
                .body(Map.of("token", token)).retrieve().body(Views.User.class)));
    }

    // ---------- members ----------

    public List<Member> members(long accountId) {
        return call(() -> members.get().uri(u -> u.path("/api/members").queryParam("accountId", accountId).build())
                .retrieve().body(new ParameterizedTypeReference<>() {}));
    }

    public Member member(long id) {
        return call(() -> members.get().uri("/api/members/{id}", id).retrieve().body(Member.class));
    }

    public Member saveMember(Member member) {
        return member.getId() == null
                ? call(() -> members.post().uri("/api/members").body(member).retrieve().body(Member.class))
                : call(() -> members.put().uri("/api/members/{id}", member.getId()).body(member).retrieve().body(Member.class));
    }

    public void deleteMember(long id) {
        call(() -> records.delete().uri("/api/records/member/{id}", id).retrieve().toBodilessEntity());
        call(() -> members.delete().uri("/api/members/{id}", id).retrieve().toBodilessEntity());
    }

    // ---------- metrics ----------

    public List<Metric> latestMetrics(long memberId) {
        return call(() -> records.get().uri(u -> u.path("/api/vitals/latest").queryParam("memberId", memberId).build())
                .retrieve().body(new ParameterizedTypeReference<>() {}));
    }

    public List<Metric> metrics(long memberId, MetricType type, int days) {
        return call(() -> records.get().uri(u -> u.path("/api/vitals").queryParam("memberId", memberId)
                        .queryParam("type", type.name()).queryParam("days", days).queryParam("limit", 1000).build())
                .retrieve().body(new ParameterizedTypeReference<>() {}));
    }

    public Metric metric(long id) {
        return call(() -> records.get().uri("/api/vitals/{id}", id).retrieve().body(Metric.class));
    }

    public void addMetric(Metric metric) {
        call(() -> records.post().uri("/api/vitals").body(metric).retrieve().toBodilessEntity());
    }

    public int addMetrics(List<Metric> metrics) {
        return call(() -> records.post().uri("/api/vitals/batch").body(metrics).retrieve().body(JsonNode.class))
                .path("saved").asInt();
    }

    public void deleteMetric(long id) {
        call(() -> records.delete().uri("/api/vitals/{id}", id).retrieve().toBodilessEntity());
    }

    // ---------- medications / appointments / vaccinations ----------

    public List<Medication> medications(long memberId) {
        return call(() -> records.get().uri(u -> u.path("/api/medications").queryParam("memberId", memberId).build())
                .retrieve().body(new ParameterizedTypeReference<>() {}));
    }

    public Medication medication(long id) {
        return call(() -> records.get().uri("/api/medications/{id}", id).retrieve().body(Medication.class));
    }

    public void saveMedication(Medication m) {
        save("/api/medications", m.getId(), m);
    }

    public void deleteMedication(long id) {
        call(() -> records.delete().uri("/api/medications/{id}", id).retrieve().toBodilessEntity());
    }

    public List<Appointment> appointments(long memberId, boolean upcomingOnly) {
        return call(() -> records.get().uri(u -> u.path("/api/appointments").queryParam("memberId", memberId)
                        .queryParam("upcomingOnly", upcomingOnly).build())
                .retrieve().body(new ParameterizedTypeReference<>() {}));
    }

    public Appointment appointment(long id) {
        return call(() -> records.get().uri("/api/appointments/{id}", id).retrieve().body(Appointment.class));
    }

    public void saveAppointment(Appointment a) {
        save("/api/appointments", a.getId(), a);
    }

    public void deleteAppointment(long id) {
        call(() -> records.delete().uri("/api/appointments/{id}", id).retrieve().toBodilessEntity());
    }

    public List<Vaccination> vaccinations(long memberId, boolean pendingOnly) {
        return call(() -> records.get().uri(u -> u.path("/api/vaccinations").queryParam("memberId", memberId)
                        .queryParam("pendingOnly", pendingOnly).build())
                .retrieve().body(new ParameterizedTypeReference<>() {}));
    }

    public Vaccination vaccination(long id) {
        return call(() -> records.get().uri("/api/vaccinations/{id}", id).retrieve().body(Vaccination.class));
    }

    public void saveVaccination(Vaccination v) {
        save("/api/vaccinations", v.getId(), v);
    }

    public void deleteVaccination(long id) {
        call(() -> records.delete().uri("/api/vaccinations/{id}", id).retrieve().toBodilessEntity());
    }

    // ---------- notifications ----------

    public List<Views.SentNotification> sentNotifications(long accountId) {
        return call(() -> notifications.get().uri(u -> u.path("/api/notifications").queryParam("accountId", accountId).build())
                .retrieve().body(new ParameterizedTypeReference<>() {}));
    }

    public String sendTestEmail(long accountId) {
        return call(() -> notifications.post().uri(u -> u.path("/api/notifications/test").queryParam("accountId", accountId).build())
                .retrieve().body(JsonNode.class)).path("sentTo").asText();
    }

    // ---------- AI chat ----------

    public Views.ChatReply chat(long accountId, String conversationId, String message) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("accountId", accountId);
        body.put("conversationId", conversationId);
        body.put("message", message);
        return call(() -> chat.post().uri("/api/chat").body(body).retrieve().body(Views.ChatReply.class));
    }

    public void resetChat(long accountId, String conversationId) {
        call(() -> chat.delete().uri(u -> u.path("/api/chat/{id}").queryParam("accountId", accountId).build(conversationId))
                .retrieve().toBodilessEntity());
    }

    // ---------- helpers ----------

    private void save(String path, Long id, Object body) {
        if (id == null) {
            call(() -> records.post().uri(path).body(body).retrieve().toBodilessEntity());
        } else {
            call(() -> records.put().uri(path + "/{id}", id).body(body).retrieve().toBodilessEntity());
        }
    }

    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            throw new BackendException(e.getStatusCode(), describe(e));
        } catch (IllegalStateException e) {
            // Load balancer: no instance registered yet
            throw new BackendException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "A required service is not available yet. Please try again in a moment.");
        }
    }

    /** Turns a Spring Boot error body into a readable message. */
    private String describe(RestClientResponseException e) {
        try {
            JsonNode body = objectMapper.readTree(e.getResponseBodyAsString());
            if (body.has("errors") && body.get("errors").isArray() && !body.get("errors").isEmpty()) {
                return java.util.stream.StreamSupport.stream(body.get("errors").spliterator(), false)
                        .map(err -> err.path("field").asText("") + " " + err.path("defaultMessage").asText(""))
                        .map(String::trim)
                        .collect(Collectors.joining("; "));
            }
            if (body.hasNonNull("detail")) return body.get("detail").asText();
            if (body.hasNonNull("message") && !body.get("message").asText().isBlank()) return body.get("message").asText();
        } catch (Exception ignored) {
            // not JSON
        }
        return "Request failed (" + e.getStatusCode().value() + ")";
    }
}
