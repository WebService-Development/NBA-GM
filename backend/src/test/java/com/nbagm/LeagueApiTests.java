package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LeagueApiTests {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    @Test
    void sharedRosterStartsPrivateLeagueAndScheduledGamesAddToPlayerTotals() throws Exception {
        var owner = user("manager@example.test");
        mvc.perform(get("/api/league/saves")).andExpect(status().isUnauthorized());
        var sharedPlayers = read(mvc.perform(get("/api/players").param("name", "LeBron James")));
        var shared = sharedPlayers.get(0);
        assertThat(shared.path("name").asText()).isEqualTo("LeBron James");
        var save = read(mvc.perform(post("/api/league/saves").with(owner).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"teamCode\":\"LAL\"}"))
                .andExpect(status().isCreated()));
        String path = "/api/league/saves/" + save.path("id").asText();

        mvc.perform(get(path).with(user("opponent@example.test"))).andExpect(status().isNotFound());
        var roster = read(mvc.perform(get(path).with(owner))).path("roster");
        var lebron = StreamSupport.stream(roster.spliterator(), false)
                .filter(player -> player.path("name").asText().equals("LeBron James")).findFirst().orElseThrow();
        assertThat(lebron.path("position").asText()).isEqualTo(shared.path("position").asText());
        assertThat(lebron.path("ratings").path("overall").asInt()).isEqualTo(shared.path("rating").asInt());
        assertThat(lebron.path("originalSalary").asLong()).isEqualTo(shared.path("salary").asLong());
        mvc.perform(get(path + "/season").with(owner))
                .andExpect(jsonPath("$.regularGamesTotal").value(645))
                .andExpect(jsonPath("$.regularGamesCompleted").value(0));

        var advanced = read(mvc.perform(post(path + "/season/advance").with(owner).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"NEXT_TEAM_GAME\"}")));
        assertThat(advanced.path("regularGamesCompleted").asInt()).isPositive();
        JsonNode season = read(mvc.perform(get(path + "/season/player-stats").with(owner).param("year", "2019")));
        JsonNode career = read(mvc.perform(get(path + "/season/career-stats").with(owner)));
        assertThat(season.size()).isPositive();
        assertThat(career).isEqualTo(season);
        mvc.perform(get(path + "/season/career-stats").with(user("opponent@example.test")))
                .andExpect(status().isNotFound());
    }

    @Test
    void practiceDraftUsesItsOwnRosterAndDoesNotAdvanceTheLeague() throws Exception {
        var owner = user("manager@example.test");
        var league = read(mvc.perform(post("/api/league/saves").with(owner).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"teamCode":"LAL"}
                        """)).andExpect(status().isCreated()));
        var practice = read(mvc.perform(post("/api/league/saves").with(owner).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"teamCode":"BOS","practice":true}
                        """)).andExpect(status().isCreated()));
        assertThat(league.path("practice").asBoolean()).isFalse();
        assertThat(practice.path("practice").asBoolean()).isTrue();
        assertThat(practice.path("teamCode").asText()).isEqualTo("BOS");
        assertThat(practice.path("id")).isNotEqualTo(league.path("id"));

        String leaguePath = "/api/league/saves/" + league.path("id").asText();
        String practicePath = "/api/league/saves/" + practice.path("id").asText();
        var initialLeague = read(mvc.perform(get(leaguePath).with(owner)));
        mvc.perform(get(practicePath).with(user("opponent@example.test"))).andExpect(status().isNotFound());
        mvc.perform(get(practicePath + "/season").with(owner))
                .andExpect(jsonPath("$.regularGamesTotal").value(0));
        mvc.perform(get(practicePath + "/market/trade-options").with(owner).param("partner", "LAL"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.open").value(true));
        mvc.perform(post(practicePath + "/season/advance").with(owner).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"action":"NEXT_TEAM_GAME"}
                        """)).andExpect(status().isConflict());
        mvc.perform(post(practicePath + "/offseason/lottery").with(owner).with(csrf()))
                .andExpect(status().isOk());
        var board = read(mvc.perform(post(practicePath + "/offseason/draft/advance").with(owner).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"mode":"TO_USER"}
                        """)));
        var pick = board.path("nextPick");
        assertThat(pick.path("ownerTeam").asText()).isEqualTo("BOS");
        String prospect = board.path("prospects").get(0).path("player").path("id").asText();
        var drafted = read(mvc.perform(post(practicePath + "/offseason/draft/pick").with(owner).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json.createObjectNode()
                        .put("pickId", pick.path("id").asLong()).put("sourcePlayerId", prospect)
                        .put("autoContinue", false).toString()))
                .andExpect(status().isOk())).path("results");
        assertThat(drafted.get(drafted.size() - 1).path("team").asText()).isEqualTo("BOS");
        assertThat(read(mvc.perform(get(leaguePath).with(owner)))).isEqualTo(initialLeague);
        mvc.perform(get(leaguePath + "/season").with(owner))
                .andExpect(jsonPath("$.regularGamesTotal").value(645))
                .andExpect(jsonPath("$.regularGamesCompleted").value(0));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsByteArray());
    }
}
