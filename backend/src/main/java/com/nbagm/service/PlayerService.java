package com.nbagm.service;

import com.nbagm.dto.PlayerRequest;
import com.nbagm.dto.PlayerResponse;
import com.nbagm.entity.Player;
import com.nbagm.entity.Position;
import com.nbagm.entity.Team;
import com.nbagm.exception.NotFoundException;
import com.nbagm.repository.PlayerRepository;
import com.nbagm.repository.TeamRepository;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class PlayerService {

    private static final int MIN_ROSTER = 10;
    private static final int MAX_ROSTER = 15;

    private final PlayerRepository playerRepository;
    private final TeamRepository teamRepository;
    private final PlayerNameAliases aliases;

    public PlayerService(PlayerRepository playerRepository, TeamRepository teamRepository, PlayerNameAliases aliases) {
        this.playerRepository = playerRepository;
        this.teamRepository = teamRepository;
        this.aliases = aliases;
    }

    public PlayerResponse findById(Long id) {
        return PlayerResponse.from(getPlayer(id));
    }

    public List<PlayerResponse> findByTeam(Long teamId) {
        getTeam(teamId);
        return toResponses(playerRepository.findByTeamId(teamId));
    }

    public List<PlayerResponse> search(String name, Position position, Long teamId, String sort, String direction) {
        String query = name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
        String pattern = "%" + query.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        List<String> aliasNames = aliases.matchingNames(query);
        List<Player> players = playerRepository.findAll((player, criteria, builder) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (!query.isEmpty()) {
                Predicate nameMatch = builder.like(builder.lower(player.get("name")), pattern, '!');
                if (!aliasNames.isEmpty()) nameMatch = builder.or(nameMatch, player.get("name").in(aliasNames));
                conditions.add(nameMatch);
            }
            if (position != null) conditions.add(builder.equal(player.get("position"), position));
            if (teamId != null) conditions.add(builder.equal(player.get("team").get("id"), teamId));
            return builder.and(conditions.toArray(Predicate[]::new));
        }, playerOrder(sort, direction));
        return toResponses(players);
    }

    private static Sort playerOrder(String requestedSort, String requestedDirection) {
        String sort = requestedSort == null ? "id" : requestedSort.strip().toLowerCase(Locale.ROOT);
        if (!List.of("id", "name", "rating", "potential", "salary", "age").contains(sort)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "지원하지 않는 선수 정렬 기준입니다.");
        }
        Sort.Direction defaultDirection = switch (sort) {
            case "rating", "potential", "salary" -> Sort.Direction.DESC;
            default -> Sort.Direction.ASC;
        };
        Sort.Direction direction = requestedDirection == null ? defaultDirection
                : Sort.Direction.fromOptionalString(requestedDirection.strip()).orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "정렬 방향은 asc 또는 desc여야 합니다."));
        Sort order = Sort.by(direction, sort);
        return sort.equals("id") ? order : order.and(Sort.by("id"));
    }

    @Transactional
    public PlayerResponse create(PlayerRequest request) {
        Team team = getTeamOrNull(request.teamId());
        List<Long> clubs = lockTeams(null, request.teamId());
        checkRosterMove(null, team, clubs);
        Player player = new Player(
                request.name(),
                request.age(),
                request.position(),
                request.rating(),
                request.potential(),
                request.salary(),
                team
        );
        return PlayerResponse.from(playerRepository.save(player));
    }

    @Transactional
    public PlayerResponse update(Long id, PlayerRequest request) {
        Long fromId = teamBeforeLock(id);
        Team team = getTeamOrNull(request.teamId());
        List<Long> clubs = lockTeams(fromId, request.teamId());
        Player player = lockPlayer(id, fromId);
        checkRosterMove(player.getTeam(), team, clubs);
        player.update(
                request.name(),
                request.age(),
                request.position(),
                request.rating(),
                request.potential(),
                request.salary(),
                team
        );
        return PlayerResponse.from(player);
    }

    @Transactional
    public void delete(Long id) {
        Long fromId = teamBeforeLock(id);
        List<Long> clubs = lockTeams(fromId, null);
        Player player = lockPlayer(id, fromId);
        checkRosterMove(player.getTeam(), null, clubs);
        playerRepository.delete(player);
    }

    private Long teamBeforeLock(Long playerId) {
        return playerRepository.findRosterMembership(playerId)
                .orElseThrow(() -> new NotFoundException("선수를 찾을 수 없습니다. id=" + playerId))
                .getTeamId();
    }

    private List<Long> lockTeams(Long fromId, Long toId) {
        // Lock the team rows first, in the same order as trades and games.
        List<Long> ids = Stream.of(fromId, toId).filter(Objects::nonNull).distinct().toList();
        if (!ids.isEmpty()) teamRepository.lockTradeTeams(ids);
        return ids;
    }

    private Player lockPlayer(Long id, Long originalTeamId) {
        Player player = playerRepository.lockById(id)
                .orElseThrow(() -> new NotFoundException("선수를 찾을 수 없습니다. id=" + id));
        if (!Objects.equals(teamId(player.getTeam()), originalTeamId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "선수의 소속 팀이 바뀌었습니다. 다시 시도해 주세요.");
        }
        return player;
    }

    private void checkRosterMove(Team from, Team to, List<Long> lockedTeams) {
        Long fromId = teamId(from);
        Long toId = teamId(to);
        if (Objects.equals(fromId, toId)) return;
        // A locking read sees roster changes committed while this transaction waited for the team lock.
        var roster = playerRepository.lockTradeRosters(lockedTeams);
        if (to != null && roster.stream().filter(player -> toId.equals(teamId(player.getTeam()))).count() >= MAX_ROSTER) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    to.getName() + " 선수단이 가득 찼습니다. 최대 " + MAX_ROSTER + "명까지 등록할 수 있습니다.");
        }
        if (from != null && roster.stream().filter(player -> fromId.equals(teamId(player.getTeam()))).count() <= MIN_ROSTER) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    from.getName() + " 선수단은 최소 " + MIN_ROSTER + "명이어야 합니다.");
        }
    }

    private static Long teamId(Team team) {
        return team == null ? null : team.getId();
    }

    private Player getPlayer(Long id) {
        return playerRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("선수를 찾을 수 없습니다. id=" + id));
    }

    private Team getTeam(Long teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new NotFoundException("구단을 찾을 수 없습니다. id=" + teamId));
    }

    private Team getTeamOrNull(Long teamId) {
        return teamId == null ? null : getTeam(teamId);
    }

    private List<PlayerResponse> toResponses(List<Player> players) {
        return players.stream().map(PlayerResponse::from).toList();
    }
}
