package com.familyhealth.notification;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Component
class ServiceClients {

    private final RestClient records;
    private final RestClient members;
    private final RestClient users;

    ServiceClients(RestClient.Builder lb) {
        this.records = lb.clone().baseUrl("http://health-record-service").build();
        this.members = lb.clone().baseUrl("http://member-service").build();
        this.users = lb.clone().baseUrl("http://user-service").build();
    }

    List<Dtos.Medication> medicationsWithReminders() {
        return records.get().uri("/api/medications/with-reminders").retrieve().body(new ParameterizedTypeReference<>() {});
    }

    List<Dtos.Appointment> appointmentsBetween(LocalDateTime from, LocalDateTime to) {
        return records.get().uri(u -> u.path("/api/appointments/reminder-window")
                        .queryParam("from", from).queryParam("to", to).build())
                .retrieve().body(new ParameterizedTypeReference<>() {});
    }

    List<Dtos.Vaccination> vaccinationsDue(LocalDate from, LocalDate to) {
        return records.get().uri(u -> u.path("/api/vaccinations/due")
                        .queryParam("from", from).queryParam("to", to).build())
                .retrieve().body(new ParameterizedTypeReference<>() {});
    }

    Dtos.Member member(Long id) {
        return members.get().uri("/api/members/{id}", id).retrieve().body(Dtos.Member.class);
    }

    Dtos.User user(Long id) {
        return users.get().uri("/internal/users/{id}", id).retrieve().body(Dtos.User.class);
    }
}
