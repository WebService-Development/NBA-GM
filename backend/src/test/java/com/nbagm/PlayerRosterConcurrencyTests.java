package com.nbagm;

import static org.assertj.core.api.Assertions.assertThat;

import com.nbagm.dto.PlayerRequest;
import com.nbagm.entity.Position;
import com.nbagm.repository.PlayerRepository;
import com.nbagm.repository.TeamRepository;
import com.nbagm.service.PlayerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest
class PlayerRosterConcurrencyTests {
    @Autowired TeamRepository teams;
    @Autowired PlayerRepository players;
    @Autowired PlayerService service;
    @Autowired JdbcTemplate database;
    @Autowired PlatformTransactionManager manager;

    @Test
    void twoTransactionsCompetingForTheLastRosterSlotKeepTheRosterAtFifteen() {
        long teamId = teams.findAll().stream().filter(team -> team.getAbbreviation().equals("LAL"))
                .findFirst().orElseThrow().getId();
        long original = players.findByTeamId(teamId).getFirst().getId();
        database.update("update player set team_id = null where id = ?", original);
        var transaction = new TransactionTemplate(manager);
        var overlapping = new TransactionTemplate(manager);
        overlapping.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        try {
            try {
                transaction.executeWithoutResult(first -> {
                    // Start the first request's consistent read before the other request commits.
                    assertThat(players.countByTeamId(teamId)).isEqualTo(14);
                    overlapping.executeWithoutResult(second -> service.create(request("Roster QA first", teamId)));
                    service.create(request("Roster QA second", teamId));
                });
            } catch (ResponseStatusException conflict) {
                assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            }
            assertThat(players.countByTeamId(teamId)).isEqualTo(15);
        } finally {
            database.update("delete from player where team_id = ? and name in ('Roster QA first', 'Roster QA second')", teamId);
            database.update("update player set team_id = ? where id = ?", teamId, original);
        }
    }

    private PlayerRequest request(String name, long teamId) {
        return new PlayerRequest(name, 24, Position.SG, 60, 65, 1_000_000L, teamId);
    }
}
