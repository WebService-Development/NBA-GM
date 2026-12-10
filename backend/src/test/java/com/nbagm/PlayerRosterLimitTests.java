package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nbagm.entity.Player;
import com.nbagm.entity.Team;
import com.nbagm.repository.PlayerRepository;
import com.nbagm.repository.TeamRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class PlayerRosterLimitTests {
    @Autowired
    MockMvc mvc;
    @Autowired
    TeamRepository teams;
    @Autowired
    PlayerRepository players;

    @Test
    void fullTeamRejectsNewPlayerButFreeAgentCanBeAdded() throws Exception {
        Team lakers = team("LAL");
        assertThat(players.countByTeamId(lakers.getId())).isEqualTo(15);

        mvc.perform(json(post("/api/players"), playerJson(lakers.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Los Angeles Lakers 선수단이 가득 찼습니다. 최대 15명까지 등록할 수 있습니다."));
        assertThat(players.countByTeamId(lakers.getId())).isEqualTo(15);

        mvc.perform(json(post("/api/players"), playerJson(null))).andExpect(status().isCreated());
    }

    @Test
    void movingPlayerChecksBothTeams() throws Exception {
        Team lakers = team("LAL");
        Team celtics = team("BOS");
        List<Player> celticsRoster = players.findByTeamId(celtics.getId());
        mvc.perform(delete("/api/players/{id}", celticsRoster.get(0).getId()).with(csrf()))
                .andExpect(status().isNoContent());

        List<Player> lakersRoster = players.findByTeamId(lakers.getId());
        mvc.perform(json(put("/api/players/{id}", lakersRoster.get(0).getId()), playerJson(celtics.getId())))
                .andExpect(status().isOk());
        assertThat(players.countByTeamId(celtics.getId())).isEqualTo(15);

        mvc.perform(json(put("/api/players/{id}", lakersRoster.get(1).getId()), playerJson(celtics.getId())))
                .andExpect(status().isConflict());
        mvc.perform(json(put("/api/players/{id}", lakersRoster.get(1).getId()), playerJson(lakers.getId())))
                .andExpect(status().isOk());
    }

    @Test
    void teamCannotDropBelowTenPlayers() throws Exception {
        Team hawks = team("ATL");
        List<Player> roster = players.findByTeamId(hawks.getId());
        for (int i = 0; i < 5; i++) {
            mvc.perform(delete("/api/players/{id}", roster.get(i).getId()).with(csrf())).andExpect(status().isNoContent());
        }
        assertThat(players.countByTeamId(hawks.getId())).isEqualTo(10);

        mvc.perform(delete("/api/players/{id}", roster.get(5).getId()).with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Atlanta Hawks 선수단은 최소 10명이어야 합니다."));
        mvc.perform(json(put("/api/players/{id}", roster.get(5).getId()), playerJson(null)))
                .andExpect(status().isConflict());
        assertThat(players.countByTeamId(hawks.getId())).isEqualTo(10);
    }

    @Test
    void leagueModeStillStartsAfterRejectedPlayer() throws Exception {
        mvc.perform(json(post("/api/players"), playerJson(team("ATL").getId()))).andExpect(status().isConflict());

        mvc.perform(post("/api/league/saves").with(user("roster_gm")).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"teamCode\":\"ATL\"}"))
                .andExpect(status().isCreated());
    }

    private Team team(String abbreviation) {
        return teams.findAll().stream().filter(team -> team.getAbbreviation().equals(abbreviation)).findFirst().orElseThrow();
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String playerJson(Long teamId) {
        return """
                {"name":"Roster Test","age":24,"position":"SG","rating":60,"potential":65,"salary":1000000,"teamId":%s}
                """.formatted(teamId);
    }
}
