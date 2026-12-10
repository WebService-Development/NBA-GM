package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nbagm.dto.PlayerRequest;
import com.nbagm.dto.TradeRequest;
import com.nbagm.repository.PlayerRepository;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(roles = "ADMIN")
class IntegrationScenarioTests {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlayerRepository players;

    // 요청마다 영속성 컨텍스트 분리
    private void newRequest() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void tradedPlayerIsRecordedForNewTeamInSubsequentGame() throws Exception {
        JsonNode outgoing = player("Mike Muscala");
        JsonNode incoming = player("Alex Len");
        long from = outgoing.get("teamId").asLong();
        long to = incoming.get("teamId").asLong();
        long opponent = teamId("BOS");

        // 가치 차이가 큰 거래는 409
        mvc.perform(post("/api/trades").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new TradeRequest(from, to,
                                List.of(player("LeBron James").get("id").asLong()), List.of(incoming.get("id").asLong())))))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/trades").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new TradeRequest(from, to,
                                List.of(outgoing.get("id").asLong()), List.of(incoming.get("id").asLong())))))
                .andExpect(status().isCreated());
        newRequest();

        JsonNode fromGame = read(play(from, opponent, 31L).andExpect(status().isCreated()));
        assertThat(line(fromGame.get("homeStats"), "Mike Muscala")).isNull();
        JsonNode toGame = read(play(to, opponent, 32L).andExpect(status().isCreated()));
        assertThat(line(toGame.get("homeStats"), "Alex Len")).isNull();

        // 경기 기록에는 현재 소속 선수만
        assertOnlyCurrentRoster(fromGame.get("homeStats"), from);
        assertOnlyCurrentRoster(toGame.get("homeStats"), to);
        JsonNode movedLine = line(toGame.get("homeStats"), "Mike Muscala");
        if (movedLine != null) assertThat(movedLine.get("teamId").asLong()).isEqualTo(to);
    }

    private void assertOnlyCurrentRoster(JsonNode stats, long teamId) throws Exception {
        JsonNode roster = read(mvc.perform(get("/api/players").param("teamId", String.valueOf(teamId)))
                .andExpect(status().isOk()));
        List<Long> ids = new ArrayList<>();
        for (JsonNode player : roster) ids.add(player.get("id").asLong());
        for (JsonNode stat : stats) {
            assertThat(stat.get("teamId").asLong()).isEqualTo(teamId);
            assertThat(ids).contains(stat.get("playerId").asLong());
        }
    }

    @Test
    void createdHighRatedPlayerEntersRotationAndShortRosterIsRejected() throws Exception {
        long lakers = teamId("LAL");
        JsonNode lowestRated = read(mvc.perform(get("/api/players")
                .param("teamId", String.valueOf(lakers)).param("sort", "rating").param("direction", "asc"))).get(0);
        mvc.perform(delete("/api/players/{id}", lowestRated.get("id").asLong()).with(csrf()))
                .andExpect(status().isNoContent());
        JsonNode created = read(mvc.perform(post("/api/players").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new PlayerRequest(
                                "Scenario Star", 22, com.nbagm.entity.Position.SG, 100, 100,
                                1_000_000L, lakers))))
                .andExpect(status().isCreated()));

        JsonNode played = read(play(lakers, teamId("BOS"), 41L).andExpect(status().isCreated()));
        assertThat(line(played.get("homeStats"), "Scenario Star")).isNotNull();
        newRequest();

        var roster = players.findByTeamId(lakers);
        players.deleteAll(roster.subList(0, roster.size() - 4));
        newRequest();
        play(lakers, teamId("BOS"), 42L).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").isNotEmpty());
        assertThat(created.get("name").asText()).isEqualTo("Scenario Star");
    }

    @Test
    void sameSeedChangesWhenRosterStrengthChanges() throws Exception {
        long lakers = teamId("LAL");
        long celtics = teamId("BOS");
        JsonNode lowestRated = read(mvc.perform(get("/api/players")
                        .param("teamId", String.valueOf(lakers)).param("sort", "rating").param("direction", "asc")))
                .get(0);
        JsonNode before = read(play(lakers, celtics, 51L).andExpect(status().isCreated()));

        mvc.perform(put("/api/players/{id}", lowestRated.get("id").asLong()).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new PlayerRequest(
                                lowestRated.get("name").asText(), lowestRated.get("age").asInt(),
                                com.nbagm.entity.Position.valueOf(lowestRated.get("position").asText()),
                                100, lowestRated.get("potential").asInt(), lowestRated.get("salary").asLong(), lakers))))
                .andExpect(status().isOk());

        JsonNode after = read(play(lakers, celtics, 51L).andExpect(status().isCreated()));
        assertThat(after.get("game").get("homeRating")).isNotEqualTo(before.get("game").get("homeRating"));
    }

    @Test
    void allTeamsCanPlayAndScoresEqualPlayerPointsWithoutDraws() throws Exception {
        JsonNode teams = read(mvc.perform(get("/api/teams")).andExpect(status().isOk()));
        assertThat(teams).hasSize(30);
        List<Long> ids = new ArrayList<>();
        for (JsonNode team : teams) ids.add(team.get("id").asLong());

        for (int i = 0; i < ids.size(); i += 2) {
            JsonNode played = read(play(ids.get(i), ids.get(i + 1), 60L + i).andExpect(status().isCreated()));
            JsonNode game = played.get("game");
            assertThat(game.get("homeScore").asInt()).isNotEqualTo(game.get("awayScore").asInt());
            assertThat(sumPoints(played.get("homeStats"))).isEqualTo(game.get("homeScore").asInt());
            assertThat(sumPoints(played.get("awayStats"))).isEqualTo(game.get("awayScore").asInt());
        }
    }

    @Test
    void searchAndSortRemainIndependentFromGameHistoryAndDeletedPlayerRecordSurvives() throws Exception {
        long lakers = teamId("LAL");
        JsonNode before = read(mvc.perform(get("/api/players")).andExpect(status().isOk()));
        JsonNode played = read(play(lakers, teamId("BOS"), 71L).andExpect(status().isCreated()));
        JsonNode lebron = player("LeBron James");
        newRequest();

        mvc.perform(delete("/api/players/{id}", lebron.get("id").asLong()).with(csrf())).andExpect(status().isNoContent());
        newRequest();
        mvc.perform(get("/api/players/search").param("name", "LeBron James"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        JsonNode after = read(mvc.perform(get("/api/players").param("sort", "rating").param("direction", "desc")))
                ;
        assertThat(after.size()).isEqualTo(before.size() - 1);
        JsonNode detail = read(mvc.perform(get("/api/games/{id}", played.get("game").get("id").asLong()))
                .andExpect(status().isOk()));
        JsonNode lebronLine = line(detail.get("homeStats"), "LeBron James");
        if (lebronLine == null) lebronLine = line(detail.get("awayStats"), "LeBron James");
        assertThat(lebronLine).isNotNull();
        assertThat(lebronLine.get("playerId").isNull()).isTrue();
    }

    @Test
    void malformedInputsReturnStructuredErrors() throws Exception {
        mvc.perform(get("/api/games/not-a-number"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
        mvc.perform(post("/api/games").with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").isNotEmpty());
        // 없는 id는 404
        mvc.perform(get("/api/games/{id}", -1))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").isNotEmpty());
        mvc.perform(get("/api/games").param("teamId", "-1"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    private ResultActions play(long home, long away, long seed) throws Exception {
        return mvc.perform(post("/api/games").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(new com.nbagm.dto.GameRequest(home, away, seed))));
    }

    private JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private long teamId(String abbreviation) throws Exception {
        for (JsonNode team : read(mvc.perform(get("/api/teams")).andExpect(status().isOk()))) {
            if (team.get("abbreviation").asText().equals(abbreviation)) return team.get("id").asLong();
        }
        throw new AssertionError("team not found: " + abbreviation);
    }

    private JsonNode player(String name) throws Exception {
        JsonNode rows = read(mvc.perform(get("/api/players/search").param("name", name))
                .andExpect(status().isOk()));
        assertThat(rows).hasSize(1);
        return rows.get(0);
    }

    private static JsonNode line(JsonNode stats, String name) {
        for (JsonNode stat : stats) {
            if (stat.get("playerName").asText().equals(name)) return stat;
        }
        return null;
    }

    private static int sumPoints(JsonNode stats) {
        int sum = 0;
        for (JsonNode stat : stats) sum += stat.get("points").asInt();
        return sum;
    }
}
