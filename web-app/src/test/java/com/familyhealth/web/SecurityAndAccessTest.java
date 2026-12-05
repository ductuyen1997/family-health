package com.familyhealth.web;

import com.familyhealth.web.client.BackendClient;
import com.familyhealth.web.client.Member;
import com.familyhealth.web.client.Metric;
import com.familyhealth.web.security.AccountPrincipal;
import com.familyhealth.web.security.RemoteAuthenticationProvider;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureMockMvc
class SecurityAndAccessTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    BackendClient backend;

    private static final AccountPrincipal ALICE = new AccountPrincipal(1, "alice@example.com", "Alice");

    private static Member member(long id, long accountId) {
        Member m = new Member();
        m.setId(id);
        m.setAccountId(accountId);
        m.setFullName("Member " + id);
        m.setRelationship("CHILD");
        return m;
    }

    @Test
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/")).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void loginAndRegisterPagesArePublic() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/register")).andExpect(status().isOk());
    }

    @Test
    void dashboardRendersForLoggedInUser() throws Exception {
        when(backend.members(1)).thenReturn(List.of(member(5, 1)));
        mvc.perform(get("/").with(authentication(RemoteAuthenticationProvider.authenticated(ALICE))))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Member 5")));
    }

    @Test
    void cannotViewAnotherAccountsMember() throws Exception {
        when(backend.member(9)).thenReturn(member(9, 2)); // belongs to account 2
        mvc.perform(get("/members/9").with(authentication(RemoteAuthenticationProvider.authenticated(ALICE))))
                .andExpect(status().isNotFound());
    }

    @Test
    void cannotAddMetricToAnotherAccountsMember() throws Exception {
        when(backend.member(9)).thenReturn(member(9, 2));
        mvc.perform(post("/members/9/metrics").with(csrf())
                        .with(authentication(RemoteAuthenticationProvider.authenticated(ALICE)))
                        .param("type", "WEIGHT").param("value", "70").param("measuredAt", "2026-12-01T08:00"))
                .andExpect(status().isNotFound());
        verify(backend, never()).addMetric(any(Metric.class));
    }

    @Test
    void cannotDeleteRecordOfAnotherMemberViaOwnMemberUrl() throws Exception {
        when(backend.member(5)).thenReturn(member(5, 1));
        Metric foreign = new Metric();
        foreign.setId(77L);
        foreign.setMemberId(9L); // not member 5
        when(backend.metric(77)).thenReturn(foreign);
        mvc.perform(post("/members/5/metrics/77/delete").with(csrf())
                        .with(authentication(RemoteAuthenticationProvider.authenticated(ALICE))))
                .andExpect(status().isNotFound());
        verify(backend, never()).deleteMetric(anyLong());
    }

    @Test
    void ingestRequiresDeviceToken() throws Exception {
        mvc.perform(post("/api/ingest/measurements").contentType("application/json")
                        .content("{\"memberId\":1,\"measurements\":[{\"type\":\"STEPS\",\"value\":100}]}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void postWithoutCsrfIsRejected() throws Exception {
        mvc.perform(post("/members/5/delete").with(authentication(RemoteAuthenticationProvider.authenticated(ALICE))))
                .andExpect(status().isForbidden());
    }
}
