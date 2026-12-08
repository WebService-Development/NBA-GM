package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nbagm.entity.User;
import com.nbagm.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityApiTests {
    private static final String GAME = "{\"homeTeamId\":1,\"awayTeamId\":2,\"seed\":1}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void passwordIsStoredAsBcryptHash() throws Exception {
        signup("hash_check", "password123");
        User user = userRepository.findByUsername("hash_check").orElseThrow();
        assertThat(user.getPassword()).isNotEqualTo("password123").startsWith("$2a$");
        assertThat(passwordEncoder.matches("password123", user.getPassword())).isTrue();
    }

    @Test
    void signupValidatesInputAndRejectsDuplicates() throws Exception {
        signup("dup_user", "password123");
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"dup_user\",\"password\":\"password123\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("이미 사용 중인 아이디입니다."));
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"a!\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void adminUsernameIsReserved() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"Admin\",\"password\":\"password123\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void signupAlwaysCreatesUserRole() throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"sneaky\",\"password\":\"password123\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void loginFailureDoesNotRevealWhichPartIsWrong() throws Exception {
        signup("real_user", "password123");
        String message = "아이디 또는 비밀번호가 올바르지 않습니다.";
        login("real_user", "wrong-password").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(message));
        login("no_such_user", "password123").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(message));
    }

    @Test
    void anonymousCanReadButNotWrite() throws Exception {
        mvc.perform(get("/api/players")).andExpect(status().isOk());
        mvc.perform(get("/api/games")).andExpect(status().isOk());
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."));
        mvc.perform(post("/api/games").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/trades/preview").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void userCanPlayGamesButCannotManagePlayers() throws Exception {
        mvc.perform(post("/api/games").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/players").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"age\":20,\"position\":\"PG\",\"rating\":50,\"potential\":60,\"salary\":1000000,\"teamId\":1}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("권한이 없습니다."));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/players/1").with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "USER")
    void writeWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("CSRF 토큰이 없거나 올바르지 않습니다."));
        mvc.perform(post("/api/games").header("X-XSRF-TOKEN", "forged").contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isForbidden());
    }

    @Test
    void swaggerIsPublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    private void signup(String username, String password) throws Exception {
        mvc.perform(post("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"));
    }
}
