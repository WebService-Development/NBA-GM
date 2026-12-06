package com.nbagm.service;

import com.nbagm.dto.TradeRequest;
import com.nbagm.entity.Player;
import com.nbagm.entity.Team;
import com.nbagm.entity.TradeRecord;
import com.nbagm.entity.TradeRecord.PlayerMovement;
import com.nbagm.exception.NotFoundException;
import com.nbagm.repository.PlayerRepository;
import com.nbagm.repository.TeamRepository;
import com.nbagm.repository.TradeRecordRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class TradeService {
    private static final long SALARY_CAP = 101_869_000;
    private static final int MIN_ROSTER = 10;
    private static final int MAX_ROSTER = 15;
    private static final double MIN_VALUE_RATIO = 0.88;

    private final PlayerRepository players;
    private final TeamRepository teams;
    private final TradeRecordRepository history;

    public TradeService(PlayerRepository players, TeamRepository teams, TradeRecordRepository history) {
        this.players = players;
        this.teams = teams;
        this.history = history;
    }

    public Preview preview(TradeRequest request) {
        List<Long> ids = selectedTeams(request);
        return proposal(request, teams.findAllById(ids), players.findByTeamIdInOrderByIdAsc(ids)).preview();
    }

    @Transactional
    public Result execute(TradeRequest request) {
        List<Long> ids = selectedTeams(request);
        // Lock teams first so requests involving the same club re-evaluate the newest roster.
        List<Team> clubs = teams.lockTradeTeams(ids);
        Proposal proposal = proposal(request, clubs, players.lockTradeRosters(ids));
        if (!proposal.preview().allowed()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.join(" ", proposal.preview().reasons()));
        }

        List<PlayerMovement> movements = new ArrayList<>();
        transfer(proposal.outgoing(), proposal.partner(), movements);
        transfer(proposal.incoming(), proposal.team(), movements);
        return Result.from(history.save(new TradeRecord(proposal.team(), proposal.partner(), movements)));
    }

    public List<Result> recent(Long teamId) {
        if (!teams.existsById(teamId)) throw new NotFoundException("구단을 찾을 수 없습니다.");
        return history.findTop10ByTeamIdOrPartnerTeamIdOrderByIdDesc(teamId, teamId)
                .stream().map(Result::from).toList();
    }

    private static List<Long> selectedTeams(TradeRequest request) {
        if (request.teamId().equals(request.partnerTeamId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "다른 구단을 선택하세요.");
        }
        var uniquePlayers = new HashSet<>(request.outgoingPlayerIds());
        uniquePlayers.addAll(request.incomingPlayerIds());
        if (uniquePlayers.size() != request.outgoingPlayerIds().size() + request.incomingPlayerIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "같은 선수는 한 번만 선택할 수 있습니다.");
        }
        return List.of(request.teamId(), request.partnerTeamId());
    }

    private static Proposal proposal(TradeRequest request, List<Team> clubs, List<Player> rosters) {
        if (clubs.size() != 2) throw new NotFoundException("거래할 구단을 찾을 수 없습니다.");
        Team team = clubs.stream().filter(club -> club.getId().equals(request.teamId())).findFirst().orElseThrow();
        Team partner = clubs.stream().filter(club -> club.getId().equals(request.partnerTeamId())).findFirst().orElseThrow();
        List<Player> roster = rosterOf(rosters, team);
        List<Player> partnerRoster = rosterOf(rosters, partner);
        List<Player> outgoing = selectedPlayers(roster, request.outgoingPlayerIds(), team);
        List<Player> incoming = selectedPlayers(partnerRoster, request.incomingPlayerIds(), partner);
        List<String> reasons = new ArrayList<>();
        TeamImpact first = impact(team, roster, outgoing, incoming, reasons);
        TeamImpact second = impact(partner, partnerRoster, incoming, outgoing, reasons);
        double sent = value(outgoing);
        double received = value(incoming);
        if (Math.min(sent, received) < Math.max(sent, received) * MIN_VALUE_RATIO) {
            reasons.add("교환할 선수들의 전력 가치 차이가 너무 큽니다.");
        }
        return new Proposal(team, partner, outgoing, incoming, new Preview(reasons.isEmpty(), first, second, reasons));
    }

    private static List<Player> rosterOf(List<Player> rosters, Team team) {
        return rosters.stream().filter(player -> player.getTeam().getId().equals(team.getId())).toList();
    }

    private static List<Player> selectedPlayers(List<Player> roster, List<Long> ids, Team team) {
        Map<Long, Player> byId = roster.stream().collect(Collectors.toMap(Player::getId, Function.identity()));
        return ids.stream().map(id -> {
            Player player = byId.get(id);
            if (player == null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, team.getName() + " 선수단이 변경됐습니다. 선수를 다시 선택하세요.");
            }
            return player;
        }).toList();
    }

    private static TeamImpact impact(Team team, List<Player> roster, List<Player> sent, List<Player> received,
                                     List<String> reasons) {
        long payrollBefore = payroll(roster);
        long payrollAfter = payrollBefore - payroll(sent) + payroll(received);
        int rosterAfter = roster.size() - sent.size() + received.size();
        if (rosterAfter < Math.min(MIN_ROSTER, roster.size()) || rosterAfter > Math.max(MAX_ROSTER, roster.size())) {
            reasons.add(team.getName() + "의 거래 후 선수 수를 확인하세요.");
        }
        // Some seeded rosters start above the cap. Trades may lower their payroll or keep it unchanged.
        if (payrollAfter > Math.max(SALARY_CAP, payrollBefore)) {
            reasons.add(team.getName() + "의 거래 후 연봉이 허용 범위를 넘습니다.");
        }
        return new TeamImpact(team.getId(), team.getName(), rosterAfter, payrollAfter);
    }

    private static long payroll(List<Player> players) {
        return players.stream().mapToLong(Player::getSalary).sum();
    }

    private static double value(List<Player> players) {
        return players.stream().mapToDouble(player -> Math.max(10, player.getRating() - 35)
                + Math.max(0, player.getPotential() - player.getRating()) * 0.4
                + Math.max(0, 29 - player.getAge()) * 0.5).sum();
    }

    private static void transfer(List<Player> players, Team destination, List<PlayerMovement> movements) {
        for (Player player : players) {
            movements.add(new PlayerMovement(player.getId(), player.getName(), player.getTeam().getId()));
            player.update(player.getName(), player.getAge(), player.getPosition(), player.getRating(),
                    player.getPotential(), player.getSalary(), destination);
        }
    }

    private record Proposal(Team team, Team partner, List<Player> outgoing, List<Player> incoming, Preview preview) {}

    public record TeamImpact(Long teamId, String teamName, int rosterSize, long payroll) {}
    public record Preview(boolean allowed, TeamImpact team, TeamImpact partner, List<String> reasons) {}
    public record Result(Long id, Long teamId, String teamName, Long partnerTeamId, String partnerTeamName,
                         Instant tradedAt, List<PlayerMovement> movements) {
        static Result from(TradeRecord record) {
            return new Result(record.getId(), record.getTeamId(), record.getTeamName(), record.getPartnerTeamId(),
                    record.getPartnerTeamName(), record.getTradedAt(), record.getMovements());
        }
    }
}
