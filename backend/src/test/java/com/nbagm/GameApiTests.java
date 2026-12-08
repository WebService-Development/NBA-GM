package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nbagm.dto.GameRequest;
import com.nbagm.dto.TradeRequest;
import jakarta.persistence.EntityManager;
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
@WithMockUser(roles = "ADMIN") // 선수 등록·수정·삭제까지 호출하므로 관리자
class GameApiTests {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private EntityManager entityManager;

    @Test
    void playsGameAndStoresResultWithPlayerStats() throws Exception {
        long lakers = teamId("LAL");
        long celtics = teamId("BOS");

        JsonNode played = read(play(new GameRequest(lakers, celtics, 2019L)).andExpect(status().isCreated()));
        JsonNode game = played.get("game");
        assertThat(game.get("status").asText()).isEqualTo("FINISHED");
        assertThat(game.get("homeScore").asInt()).isNotEqualTo(game.get("awayScore").asInt());
        long winner = game.get("homeScore").asInt() > game.get("awayScore").asInt() ? lakers : celtics;
        assertThat(game.get("winnerTeamId").asLong()).isEqualTo(winner);
        assertThat(sumPoints(played.get("homeStats"))).isEqualTo(game.get("homeScore").asInt());
        assertThat(sumPoints(played.get("awayStats"))).isEqualTo(game.get("awayScore").asInt());
        assertThat(played.get("homeStats")).hasSize(8);
        played.get("homeStats").forEach(stat -> assertThat(stat.get("teamId").asLong()).isEqualTo(lakers));

        // 조회 결과 = 진행 결과
        newRequest();
        long id = game.get("id").asLong();
        JsonNode detail = read(mvc.perform(get("/api/games/{id}", id)).andExpect(status().isOk()));
        assertThat(detail).isEqualTo(played);

        // 같은 seed, 같은 선수단이면 같은 점수
        JsonNode again = read(play(new GameRequest(lakers, celtics, 2019L)).andExpect(status().isCreated()));
        assertThat(again.get("game").get("homeScore")).isEqualTo(game.get("homeScore"));
        assertThat(again.get("game").get("awayScore")).isEqualTo(game.get("awayScore"));

        // 팀별 경기 목록 (최신순)
        mvc.perform(get("/api/games").param("teamId", String.valueOf(celtics)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(again.get("game").get("id").asLong()));
    }

    @Test
    void rejectsInvalidRequests() throws Exception {
        long lakers = teamId("LAL");
        play(new GameRequest(lakers, lakers, null)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        play(new GameRequest(lakers, 999_999L, null)).andExpect(status().isNotFound());
        play(new GameRequest(null, lakers, null)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/games/{id}", 999_999L)).andExpect(status().isNotFound());
        mvc.perform(get("/api/games").param("teamId", "999999")).andExpect(status().isNotFound());
    }

    @Test
    void statsKeepTheTeamAtGameTimeAfterTradeAndSurvivePlayerDeletion() throws Exception {
        JsonNode muscala = player("Mike Muscala");
        JsonNode len = player("Alex Len");
        long lakers = muscala.get("teamId").asLong();
        long hawks = len.get("teamId").asLong();
        long opponent = teamId("BOS");

        JsonNode played = read(play(new GameRequest(lakers, opponent, 7L)).andExpect(status().isCreated()));
        long gameId = played.get("game").get("id").asLong();
        JsonNode muscalaLine = line(played.get("homeStats"), "Mike Muscala");
        newRequest();

        // 트레이드 후에도 경기 당시 팀으로 남음
        mvc.perform(post("/api/trades").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(new TradeRequest(lakers, hawks,
                                List.of(muscala.get("id").asLong()), List.of(len.get("id").asLong())))))
                .andExpect(status().isCreated());
        newRequest();
        JsonNode afterTrade = read(mvc.perform(get("/api/games/{id}", gameId)).andExpect(status().isOk()));
        if (muscalaLine != null) {
            assertThat(line(afterTrade.get("homeStats"), "Mike Muscala").get("teamId").asLong()).isEqualTo(lakers);
        }

        // 선수 삭제 후에도 기록 유지
        JsonNode lebron = player("LeBron James");
        mvc.perform(delete("/api/players/{id}", lebron.get("id").asLong()).with(csrf())).andExpect(status().isNoContent());
        newRequest();
        JsonNode afterDelete = read(mvc.perform(get("/api/games/{id}", gameId)).andExpect(status().isOk()));
        JsonNode lebronLine = line(afterDelete.get("homeStats"), "LeBron James");
        assertThat(lebronLine).isNotNull();
        assertThat(lebronLine.get("playerId").isNull()).isTrue();
    }

    // 요청마다 영속성 컨텍스트 분리
    private void newRequest() {
        entityManager.flush();
        entityManager.clear();
    }

    private ResultActions play(GameRequest request) throws Exception {
        return mvc.perform(post("/api/games").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsBytes(request)));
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
        JsonNode rows = read(mvc.perform(get("/api/players/search").param("name", name)).andExpect(status().isOk()));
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
