package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nbagm.entity.Role;
import com.nbagm.entity.User;
import com.nbagm.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

// 브라우저와 같은 실제 흐름(쿠키 -> 헤더)을 확인한다.
// 다른 테스트의 csrf()가 CSRF 저장소를 테스트용으로 바꿔 두기 때문에 새 컨텍스트에서 실행한다.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CsrfCookieFlowTests {
    private static final String GAME = "{\"homeTeamId\":1,\"awayTeamId\":2,\"seed\":1}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void signupLoginMeLogoutWithCsrfCookie() throws Exception {
        // 브라우저처럼: 쿠키로 받은 CSRF 토큰을 헤더에 담아 보낸다
        Cookie xsrf = mvc.perform(get("/api/auth/csrf")).andExpect(status().isNoContent())
                .andReturn().getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrf).isNotNull();
        assertThat(xsrf.isHttpOnly()).isFalse();

        mvc.perform(post("/api/auth/signup").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"gm_tester\",\"password\":\"password123\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("gm_tester"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        MvcResult login = mvc.perform(post("/api/auth/login").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"gm_tester\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("gm_tester"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertThat(session).isNotNull();

        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("gm_tester"));

        // 로그인한 사용자는 경기를 진행할 수 있다
        mvc.perform(post("/api/games").session(session).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/auth/logout").session(session).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void realUsersGetPermissionsByRole() throws Exception {
        Cookie xsrf = csrfCookie();
        userRepository.save(new User("flow_admin", passwordEncoder.encode("admin-pass-123"), Role.ADMIN));
        signup(xsrf, "flow_user", "password123");
        MockHttpSession user = login(xsrf, "flow_user", "password123");
        MockHttpSession admin = login(xsrf, "flow_admin", "admin-pass-123");

        mvc.perform(write(post("/api/games"), xsrf, user).contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isCreated());
        mvc.perform(write(post("/api/trades/preview"), xsrf, user).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamId\":1,\"partnerTeamId\":2,\"outgoingPlayerIds\":[1],\"incomingPlayerIds\":[16]}"))
                .andExpect(status().is(org.hamcrest.Matchers.not(401)))
                .andExpect(status().is(org.hamcrest.Matchers.not(403)));
        mvc.perform(write(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/players/1"), xsrf, user))
                .andExpect(status().isForbidden());
        mvc.perform(write(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/players/1"), xsrf, admin))
                .andExpect(status().isNoContent());
    }

    @Test
    void forgedOrMissingCsrfTokenIsRejected() throws Exception {
        Cookie xsrf = csrfCookie();
        signup(xsrf, "csrf_user", "password123");
        MockHttpSession session = login(xsrf, "csrf_user", "password123");

        // 쿠키는 있지만 헤더가 없거나 다른 값
        mvc.perform(post("/api/games").session(session).cookie(xsrf).contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/games").session(session).cookie(xsrf).header("X-XSRF-TOKEN", "forged")
                        .contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isForbidden());
        // 다른 브라우저에서 받은 토큰을 헤더에만 넣은 경우 (쿠키와 불일치)
        Cookie other = csrfCookie();
        mvc.perform(post("/api/games").session(session).cookie(xsrf).header("X-XSRF-TOKEN", other.getValue())
                        .contentType(MediaType.APPLICATION_JSON).content(GAME))
                .andExpect(status().isForbidden());
        // 로그아웃도 토큰 없이는 안 된다
        mvc.perform(post("/api/auth/logout").session(session).cookie(xsrf)).andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
    }

    @Test
    void loginChangesExistingSessionId() throws Exception {
        Cookie xsrf = csrfCookie();
        signup(xsrf, "fixation", "password123");
        MockHttpSession before = new MockHttpSession();
        String oldId = before.getId();
        MvcResult result = mvc.perform(write(post("/api/auth/login"), xsrf, before).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"fixation\",\"password\":\"password123\"}"))
                .andExpect(status().isOk()).andReturn();
        MockHttpSession after = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(after.getId()).isNotEqualTo(oldId);
        mvc.perform(get("/api/auth/me").session(after)).andExpect(status().isOk());
    }

    private Cookie csrfCookie() throws Exception {
        return mvc.perform(get("/api/auth/csrf")).andReturn().getResponse().getCookie("XSRF-TOKEN");
    }

    private MockHttpServletRequestBuilder write(MockHttpServletRequestBuilder request, Cookie xsrf, MockHttpSession session) {
        return request.session(session).cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private void signup(Cookie xsrf, String username, String password) throws Exception {
        mvc.perform(post("/api/auth/signup").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated());
    }

    private MockHttpSession login(Cookie xsrf, String username, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").cookie(xsrf).header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
