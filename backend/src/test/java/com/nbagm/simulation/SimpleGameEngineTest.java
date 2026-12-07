package com.nbagm.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nbagm.entity.Position;
import com.nbagm.simulation.SimulatedGame.PlayerLine;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SimpleGameEngineTest {
    private static final Position[] POSITIONS = {Position.PG, Position.SG, Position.SF, Position.PF, Position.C};
    private final SimpleGameEngine engine = new SimpleGameEngine();

    @Test
    void sameSeedGivesSameResult() {
        SimulationTeam home = team(1L, 80, 15);
        SimulationTeam away = team(2L, 78, 15);
        assertThat(engine.play(home, away, 42L)).isEqualTo(engine.play(home, away, 42L));
        assertThat(engine.play(home, away, 42L)).isNotEqualTo(engine.play(home, away, 43L));
    }

    @Test
    void noTiesAndBoxScoreAddsUp() {
        SimulationTeam home = team(1L, 75, 15);
        SimulationTeam away = team(2L, 75, 15);
        for (long seed = 0; seed < 3000; seed++) {
            SimulatedGame game = engine.play(home, away, seed);
            assertThat(game.homeScore()).isNotEqualTo(game.awayScore());
            assertThat(sum(game.homeLines(), PlayerLine::points)).isEqualTo(game.homeScore());
            assertThat(sum(game.awayLines(), PlayerLine::points)).isEqualTo(game.awayScore());
            int minutes = 240 + game.overtimes() * 25;
            assertThat(sum(game.homeLines(), PlayerLine::minutes)).isEqualTo(minutes);
            assertThat(sum(game.awayLines(), PlayerLine::minutes)).isEqualTo(minutes);
            assertThat(game.homeLines()).hasSize(SimpleGameEngine.ROTATION_SIZE);
            assertThat(game.homeLines().stream().filter(PlayerLine::starter)).hasSize(SimpleGameEngine.STARTERS);
        }
    }

    @Test
    void strongerTeamUsuallyButNotAlwaysWins() {
        // 상위 8명 평균이 약 5 차이 나는 두 팀 (중립 효과를 보려고 홈/원정을 번갈아 둔다)
        SimulationTeam strong = team(1L, 82, 15);
        SimulationTeam weak = team(2L, 77, 15);
        int strongWins = 0;
        int games = 4000;
        for (long seed = 0; seed < games; seed++) {
            boolean strongAtHome = seed % 2 == 0;
            SimulatedGame game = strongAtHome ? engine.play(strong, weak, seed) : engine.play(weak, strong, seed);
            boolean homeWon = game.homeScore() > game.awayScore();
            if (homeWon == strongAtHome) strongWins++;
        }
        double rate = strongWins / (double) games;
        assertThat(rate).isBetween(0.60, 0.80);
    }

    @Test
    void homeTeamWinsSlightlyMoreBetweenEqualTeams() {
        SimulationTeam a = team(1L, 76, 15);
        SimulationTeam b = team(2L, 76, 15);
        int homeWins = 0;
        int games = 4000;
        for (long seed = 0; seed < games; seed++) {
            SimulatedGame game = engine.play(a, b, seed);
            if (game.homeScore() > game.awayScore()) homeWins++;
        }
        assertThat(homeWins / (double) games).isBetween(0.50, 0.62);
    }

    @Test
    void scoresStayInRealisticRange() {
        SimulationTeam home = team(1L, 90, 15);
        SimulationTeam away = team(2L, 60, 15);
        for (long seed = 0; seed < 2000; seed++) {
            SimulatedGame game = engine.play(home, away, seed);
            assertThat(game.homeScore()).isBetween(70, 170);
            assertThat(game.awayScore()).isBetween(60, 160);
        }
    }

    @Test
    void rotationUsesTopEightByRatingThenId() {
        List<SimulationPlayer> players = new ArrayList<>();
        players.add(new SimulationPlayer(10L, Position.PG, 70));
        players.add(new SimulationPlayer(3L, Position.C, 70));
        for (long id = 20; id < 30; id++) players.add(new SimulationPlayer(id, Position.SF, 60));
        players.add(new SimulationPlayer(99L, Position.SG, 90));
        List<SimulationPlayer> rotation = SimpleGameEngine.rotation(new SimulationTeam(1L, players));
        assertThat(rotation).hasSize(8);
        assertThat(rotation.get(0).id()).isEqualTo(99L);
        assertThat(rotation.get(1).id()).isEqualTo(3L);
        assertThat(rotation.get(2).id()).isEqualTo(10L);
    }

    @Test
    void worksWithFewerThanEightPlayersButNeedsFive() {
        SimulatedGame game = engine.play(team(1L, 75, 5), team(2L, 75, 6), 7L);
        assertThat(game.homeLines()).hasSize(5);
        assertThat(sum(game.homeLines(), PlayerLine::minutes)).isEqualTo(240 + game.overtimes() * 25);
        assertThat(game.homeLines()).allSatisfy(line -> assertThat(line.minutes()).isLessThanOrEqualTo(48 + game.overtimes() * 5));
        assertThatThrownBy(() -> engine.play(team(1L, 75, 4), team(2L, 75, 15), 1L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void apportionKeepsTotal() {
        assertThat(SimpleGameEngine.apportion(101, new double[]{1, 1, 1})).containsExactly(34, 34, 33);
        assertThat(java.util.Arrays.stream(SimpleGameEngine.apportion(117, new double[]{3.3, 0.1, 7, 2.2})).sum())
                .isEqualTo(117);
    }

    @Test
    void zeroRatingsStillSplitStatsEvenly() {
        assertThat(SimpleGameEngine.apportion(10, new double[]{0, 0, 0, 0, 0})).containsExactly(2, 2, 2, 2, 2);
        SimulatedGame game = engine.play(team(1L, 0, 8), team(2L, 0, 8), 3L);
        assertThat(sum(game.homeLines(), PlayerLine::points)).isEqualTo(game.homeScore());
        assertThat(game.homeLines().stream().mapToInt(PlayerLine::points).max().orElseThrow())
                .isLessThan(game.homeScore());
    }

    /** 평균 능력치 average 근처로 count명 (±6 범위로 고르게 퍼뜨림) */
    private static SimulationTeam team(Long teamId, int average, int count) {
        List<SimulationPlayer> players = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int rating = Math.max(0, average + 6 - (12 * i) / Math.max(1, count - 1));
            players.add(new SimulationPlayer(teamId * 100 + i, POSITIONS[i % POSITIONS.length], rating));
        }
        return new SimulationTeam(teamId, players);
    }

    private static int sum(List<PlayerLine> lines, java.util.function.ToIntFunction<PlayerLine> value) {
        return lines.stream().mapToInt(value).sum();
    }
}
