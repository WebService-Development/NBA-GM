package com.nbagm.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nbagm.repository.UserRepository;
import jakarta.persistence.EntityManager;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthenticationTests {
    @Autowired
    MockMvc mvc;
    @Autowired
    EntityManager entities;
    @Autowired
    LegacyAccountMigration migration;
    @Autowired
    UserRepository users;
    @Autowired
    ObjectMapper json;

    @Test
    void legacyEmailAccountCanLogInAndOpenItsExistingLeagueSave() throws Exception {
        String email = "auth-test@example.invalid";
        String password = "test42";
        String oldHash = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8().encode(password);
        entities.persist(new Account(email, oldHash));
        entities.flush();
        var created = mvc.perform(post("/api/league/saves").with(user(email)).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamCode\":\"LAL\"}"))
                .andExpect(status().isCreated()).andReturn();
        String id = json.readTree(created.getResponse().getContentAsByteArray()).path("id").asText();
        migration.run(null);
        Long copiedAccount = users.findByUsername(email).orElseThrow().getId();
        migration.run(null);
        assertThat(users.findByUsername(email).orElseThrow().getId()).isEqualTo(copiedAccount);

        var login = mvc.perform(authRequest("/api/auth/login", "AUTH-TEST@example.invalid", password))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value(email)).andReturn();
        var session = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(session).isNotNull();
        mvc.perform(get("/api/league/saves/" + id).session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.save.id").value(id));
        mvc.perform(get("/api/league/saves/" + id)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/league/saves/" + id).with(user("another_gm")))
                .andExpect(status().isNotFound());
    }

    @Test
    void sixCharacterPasswordsWorkAndBcryptByteLimitReturnsValidationError() throws Exception {
        mvc.perform(authRequest("/api/auth/signup", "short_gm", "test42")).andExpect(status().isCreated());
        mvc.perform(authRequest("/api/auth/login", "short_gm", "test42")).andExpect(status().isOk());
        String overLimit = "\uac00".repeat(25);
        mvc.perform(authRequest("/api/auth/signup", "long_gm", overLimit))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400));
        mvc.perform(authRequest("/api/auth/login", "short_gm", overLimit)).andExpect(status().isUnauthorized());
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder authRequest(
            String path, String username, String password) throws Exception {
        return post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(Map.of("username", username, "password", password)));
    }
}
