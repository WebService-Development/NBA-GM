package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nbagm.dto.TradeRequest;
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
class TradeAndPlayerSearchTests {
    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void combinesKoreanAndEnglishSearchWithTeamPositionAndSorting() throws Exception {
        long lakers = player("LeBron James").get("teamId").asLong();
        mvc.perform(get("/api/players").param("name", "르브론제임스")
                        .param("teamId", String.valueOf(lakers)).param("position", "SF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("LeBron James"))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/api/players/search").param("name", "lEbRoN").param("position", "PG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/players").param("name", "%_"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        var sorted = mvc.perform(get("/api/players").param("teamId", String.valueOf(lakers))
                        .param("position", "PG").param("sort", "salary").param("direction", "asc"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        var rows = json.readTree(sorted);
        assertThat(rows.size()).isGreaterThan(1);
        long last = 0;
        for (var row : rows) {
            assertThat(row.get("teamId").asLong()).isEqualTo(lakers);
            assertThat(row.get("position").asText()).isEqualTo("PG");
            long salary = row.get("salary").asLong();
            assertThat(salary).isGreaterThanOrEqualTo(last);
            last = salary;
        }
        mvc.perform(get("/api/players").param("sort", "invalid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsUnbalancedDealsAndPersistsEligibleTradesInTheOriginalPlayerRoster() throws Exception {
        JsonNode outgoing = player("Mike Muscala");
        JsonNode incoming = player("Alex Len");
        long sender = outgoing.get("teamId").asLong();
        long partner = incoming.get("teamId").asLong();
        var rejected = new TradeRequest(sender, partner,
                List.of(player("LeBron James").get("id").asLong()),
                List.of(player("Alex Poythress").get("id").asLong()));
        propose("/api/trades/preview", rejected).andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false));
        propose("/api/trades", rejected).andExpect(status().isConflict());

        var swap = new TradeRequest(sender, partner,
                List.of(outgoing.get("id").asLong()), List.of(incoming.get("id").asLong()));
        propose("/api/trades/preview", swap).andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));
        assertThat(player("Mike Muscala").get("teamId").asLong()).isEqualTo(sender);
        propose("/api/trades", swap).andExpect(status().isCreated())
                .andExpect(jsonPath("$.movements.length()").value(2));
        assertThat(player("Mike Muscala").get("teamId").asLong()).isEqualTo(partner);
        assertThat(player("Alex Len").get("teamId").asLong()).isEqualTo(sender);
        assertThat(player("Alex Len").get("salary").asLong()).isEqualTo(incoming.get("salary").asLong());
        propose("/api/trades", swap).andExpect(status().isConflict());
        mvc.perform(get("/api/trades").param("teamId", String.valueOf(sender)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].movements[0].playerName").value("Mike Muscala"));
    }

    private ResultActions propose(String path, TradeRequest request) throws Exception {
        return mvc.perform(post(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(request)));
    }

    private JsonNode player(String name) throws Exception {
        byte[] response = mvc.perform(get("/api/players/search").param("name", name))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                .andReturn().getResponse().getContentAsByteArray();
        return json.readTree(response).get(0);
    }
}
