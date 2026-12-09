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

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsByteArray());
    }
}
