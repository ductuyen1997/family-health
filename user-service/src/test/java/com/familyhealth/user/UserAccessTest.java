package com.familyhealth.user;

import com.familyhealth.security.InternalTokenIssuer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The sample data creates the demo account (id 1). */
@SpringBootTest(properties = "eureka.client.enabled=false")
@ActiveProfiles("local")
@AutoConfigureMockMvc
class UserAccessTest {

    private static final String DEMO_LOGIN = "{\"email\": \"demo@familyhealth.local\", \"password\": \"demo1234\"}";

    @Autowired MockMvc mvc;
    @Autowired InternalTokenIssuer tokens;

    @Test
    void loginNeedsAServiceToken() throws Exception {
        mvc.perform(post("/internal/users/authenticate").contentType(MediaType.APPLICATION_JSON).content(DEMO_LOGIN))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/internal/users/authenticate").header("Authorization", "Bearer " + tokens.forAccount(1))
                        .contentType(MediaType.APPLICATION_JSON).content(DEMO_LOGIN))
                .andExpect(status().isForbidden());
        mvc.perform(post("/internal/users/authenticate").header("Authorization", "Bearer " + tokens.forService())
                        .contentType(MediaType.APPLICATION_JSON).content(DEMO_LOGIN))
                .andExpect(status().isOk());
    }

    @Test
    void accountTokenOnlyReadsItsOwnAccount() throws Exception {
        mvc.perform(get("/internal/users/1").header("Authorization", "Bearer " + tokens.forAccount(1))).andExpect(status().isOk());
        mvc.perform(get("/internal/users/1").header("Authorization", "Bearer " + tokens.forAccount(2))).andExpect(status().isForbidden());
    }
}
