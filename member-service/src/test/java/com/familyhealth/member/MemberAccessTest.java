package com.familyhealth.member;

import com.familyhealth.security.InternalTokenIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The sample data seeds members 1-3 for account 1. */
@SpringBootTest(properties = "eureka.client.enabled=false")
@ActiveProfiles("local")
@AutoConfigureMockMvc
class MemberAccessTest {

    @Autowired MockMvc mvc;
    @Autowired InternalTokenIssuer tokens;

    private String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/api/members").param("accountId", "1")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/members/1").header("Authorization", "Bearer not-a-jwt")).andExpect(status().isUnauthorized());
    }

    @Test
    void healthCheckIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void accountTokenSeesOwnMembers() throws Exception {
        mvc.perform(get("/api/members").param("accountId", "1").header("Authorization", bearer(tokens.forAccount(1))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].accountId", everyItem(is(1))));
        mvc.perform(get("/api/members/1").header("Authorization", bearer(tokens.forAccount(1)))).andExpect(status().isOk());
    }

    @Test
    void accountTokenCannotReachAnotherAccount() throws Exception {
        mvc.perform(get("/api/members").param("accountId", "1").header("Authorization", bearer(tokens.forAccount(2))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/members/1").header("Authorization", bearer(tokens.forAccount(2))))
                .andExpect(status().isNotFound());
    }

    @Test
    void createdMemberBelongsToTheTokensAccount() throws Exception {
        mvc.perform(post("/api/members").header("Authorization", bearer(tokens.forAccount(5)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\": 1, \"fullName\": \"Intruder\", \"relationship\": \"OTHER\", \"dateOfBirth\": \"2000-01-01\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accountId", is(5)));
    }

    @Test
    void serviceTokenCanReadAnyMember() throws Exception {
        mvc.perform(get("/api/members/1").header("Authorization", bearer(tokens.forService()))).andExpect(status().isOk());
    }
}
