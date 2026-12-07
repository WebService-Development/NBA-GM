package com.nbagm.service;

import com.nbagm.dto.GameDetailResponse;
import com.nbagm.dto.GameRequest;
import com.nbagm.dto.GameResponse;
import com.nbagm.dto.PlayerGameStatResponse;
import com.nbagm.entity.Game;
import com.nbagm.entity.Player;
import com.nbagm.entity.PlayerGameStat;
import com.nbagm.entity.Team;
import com.nbagm.exception.NotFoundException;
import com.nbagm.repository.GameRepository;
import com.nbagm.repository.PlayerGameStatRepository;
import com.nbagm.repository.PlayerRepository;
import com.nbagm.repository.TeamRepository;
import com.nbagm.simulation.GameEngine;
import com.nbagm.simulation.SimulatedGame;
import com.nbagm.simulation.SimulatedGame.PlayerLine;
import com.nbagm.simulation.SimulationPlayer;
import com.nbagm.simulation.SimulationTeam;
import com.nbagm.simulation.SimpleGameEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class GameService {
    private final GameRepository gameRepository;
    private final PlayerGameStatRepository statRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final GameEngine engine;

    public GameService(GameRepository gameRepository, PlayerGameStatRepository statRepository,
                       TeamRepository teamRepository, PlayerRepository playerRepository, GameEngine engine) {
        this.gameRepository = gameRepository;
        this.statRepository = statRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.engine = engine;
    }

    /** 경기 한 판을 진행하고 결과와 선수 기록을 저장한다. */
    @Transactional
    public GameDetailResponse play(GameRequest request) {
        if (request.homeTeamId().equals(request.awayTeamId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "같은 팀끼리는 경기할 수 없습니다.");
        }
        List<Long> teamIds = List.of(request.homeTeamId(), request.awayTeamId());
        // 트레이드와 같은 잠금을 걸어, 경기 계산 중에 선수단이 바뀌지 않게 한다.
        List<Team> teams = teamRepository.lockTradeTeams(teamIds);
        if (teams.size() != 2) {
            throw new NotFoundException("구단을 찾을 수 없습니다.");
        }
        Team home = pick(teams, request.homeTeamId());
        Team away = pick(teams, request.awayTeamId());

        // 선수 행도 잠가서, 계산하는 동안 선수 수정·삭제가 끼어들어 기록과 어긋나지 않게 한다.
        List<Player> players = playerRepository.lockTradeRosters(teamIds);
        SimulationTeam homeInput = simulationTeam(home, players);
        SimulationTeam awayInput = simulationTeam(away, players);

        long seed = request.seed() != null ? request.seed() : ThreadLocalRandom.current().nextLong();
        SimulatedGame result = engine.play(homeInput, awayInput, seed);

        Game game = gameRepository.save(new Game(home, away));
        game.finish(result.homeScore(), result.awayScore(), result.homeRating(), result.awayRating(),
                result.overtimes(), seed);

        Map<Long, Player> byId = players.stream().collect(Collectors.toMap(Player::getId, Function.identity()));
        List<PlayerGameStat> stats = new ArrayList<>();
        addStats(stats, game, home, result.homeLines(), byId);
        addStats(stats, game, away, result.awayLines(), byId);
        statRepository.saveAll(stats);

        return new GameDetailResponse(GameResponse.from(game),
                stats.stream().filter(s -> s.getTeam() == home).map(PlayerGameStatResponse::from).toList(),
                stats.stream().filter(s -> s.getTeam() == away).map(PlayerGameStatResponse::from).toList());
    }

    public GameDetailResponse findById(Long id) {
        Game game = gameRepository.findWithTeamsById(id)
                .orElseThrow(() -> new NotFoundException("경기를 찾을 수 없습니다. id=" + id));
        Long homeId = game.getHomeTeam().getId();
        List<PlayerGameStatResponse> stats = statRepository.findByGameIdOrderByIdAsc(id).stream()
                .map(PlayerGameStatResponse::from).toList();
        return new GameDetailResponse(GameResponse.from(game),
                stats.stream().filter(s -> s.teamId().equals(homeId)).toList(),
                stats.stream().filter(s -> !s.teamId().equals(homeId)).toList());
    }

    public List<GameResponse> findAll(Long teamId) {
        if (teamId == null) {
            return gameRepository.findAllByOrderByIdDesc().stream().map(GameResponse::from).toList();
        }
        if (!teamRepository.existsById(teamId)) {
            throw new NotFoundException("구단을 찾을 수 없습니다. id=" + teamId);
        }
        return gameRepository.findByTeam(teamId).stream().map(GameResponse::from).toList();
    }

    private static Team pick(List<Team> teams, Long id) {
        return teams.stream().filter(team -> team.getId().equals(id)).findFirst().orElseThrow();
    }

    private static SimulationTeam simulationTeam(Team team, List<Player> players) {
        List<SimulationPlayer> roster = players.stream()
                .filter(player -> player.getTeam() != null && player.getTeam().getId().equals(team.getId()))
                .map(player -> new SimulationPlayer(player.getId(), player.getPosition(), player.getRating()))
                .toList();
        if (roster.size() < SimpleGameEngine.STARTERS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    team.getName() + "의 선수가 부족합니다. 최소 " + SimpleGameEngine.STARTERS + "명이 필요합니다.");
        }
        return new SimulationTeam(team.getId(), roster);
    }

    private static void addStats(List<PlayerGameStat> stats, Game game, Team team, List<PlayerLine> lines,
                                 Map<Long, Player> players) {
        for (PlayerLine line : lines) {
            stats.add(new PlayerGameStat(game, players.get(line.playerId()), team, line.starter(),
                    line.minutes(), line.points(), line.rebounds(), line.assists()));
        }
    }
}
