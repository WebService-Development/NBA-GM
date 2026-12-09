package com.nbagm.league.service;

import com.nbagm.league.dto.Catalog;
import com.nbagm.league.entity.GamePlayer;
import com.nbagm.league.entity.Player;
import com.nbagm.league.entity.Ratings;
import com.nbagm.league.entity.SaveGame;
import com.nbagm.league.entity.Team;
import com.nbagm.league.market.ClubBudget;
import com.nbagm.league.repository.LeagueCatalogPlayerRepository;
import com.nbagm.league.season.SeasonRules;
import com.nbagm.repository.PlayerRepository;
import com.nbagm.repository.TeamRepository;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
class OpeningRoster {
    private final TeamRepository sharedTeams;
    private final PlayerRepository sharedPlayers;
    private final LeagueCatalogPlayerRepository catalog;

    OpeningRoster(TeamRepository sharedTeams, PlayerRepository sharedPlayers, LeagueCatalogPlayerRepository catalog) {
        this.sharedTeams = sharedTeams;
        this.sharedPlayers = sharedPlayers;
        this.catalog = catalog;
    }

    List<GamePlayer> snapshot(SaveGame save, List<Team> league) {
        var codes = league.stream().map(Team::getCode).collect(Collectors.toSet());
        var ids = sharedTeams.findAll().stream().filter(team -> codes.contains(team.getAbbreviation()))
                .map(com.nbagm.entity.Team::getId).toList();
        if (ids.size() != codes.size()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "기존 구단 데이터가 준비된 뒤 리그를 시작하세요.");
        }
        sharedTeams.lockTradeTeams(ids);
        var rosters = sharedPlayers.lockTradeRosters(ids).stream()
                .collect(Collectors.groupingBy(player -> player.getTeam().getAbbreviation()));
        for (Team team : league) {
            int size = rosters.getOrDefault(team.getCode(), List.of()).size();
            if (size < ClubBudget.MIN_ROSTER || size > ClubBudget.MAX_ROSTER) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        team.getName() + "의 선수단 인원을 10~15명으로 맞춘 뒤 리그를 시작하세요.");
            }
        }

        var catalogPlayers = catalog.findAll();
        Map<String, Player> profiles = new HashMap<>();
        catalogPlayers.stream().filter(player -> !player.data().id().startsWith("teamdb-"))
                .forEach(player -> profiles.putIfAbsent(nameKey(player.data().name()), player));
        var used = new HashSet<String>();
        var result = new ArrayList<GamePlayer>();
        long cap = SeasonRules.forYear(save.getSeasonEndYear()).salaryCap();
        for (Team team : league) {
            var roster = rosters.get(team.getCode());
            var payroll = roster.stream().map(player -> BigInteger.valueOf(Math.max(1, player.getSalary())))
                    .reduce(BigInteger.ZERO, BigInteger::add);
            for (var player : roster) {
                Player source = profiles.get(nameKey(player.getName()));
                if (source == null || !used.add(source.data().id())) {
                    source = saveSharedProfile(player);
                }
                var profile = source.data();
                long salary = gameSalary(Math.max(1, player.getSalary()), payroll, cap);
                int endYear = Math.max(save.getSeasonEndYear(), profile.contractEndYear());
                result.add(new GamePlayer(save, source, team.getCode(), player.getAge(),
                        withSharedRatings(player, profile.ratings()), salary, endYear,
                        player.getPosition().name(), player.getSalary()));
            }
        }
        catalogPlayers.stream().filter(player -> player.data().entryType().equals("FA")
                        && !used.contains(player.data().id()))
                .map(player -> new GamePlayer(save, player, 0)).forEach(result::add);
        for (int year = SeasonRules.FIRST_YEAR; year < SeasonRules.LAST_YEAR; year++) {
            int draftYear = year;
            long prospects = catalogPlayers.stream().map(Player::data)
                    .filter(player -> player.entryType().equals("DRAFT") && player.entryYear() == draftYear
                            && !used.contains(player.id())).count();
            if (prospects < 60) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, year + "년 드래프트 후보가 60명 미만입니다.");
            }
        }
        return result;
    }

    private Player saveSharedProfile(com.nbagm.entity.Player player) {
        String position = player.getPosition().name();
        String identity = player.getId() + ":" + player.getName() + ":" + position;
        String id = "teamdb-" + UUID.nameUUIDFromBytes(identity.getBytes(StandardCharsets.UTF_8));
        return catalog.findById(id).orElseGet(() -> catalog.save(new Player(new Catalog.Player(id,
                player.getName(), player.getAge(), position, 0, 0, withSharedRatings(player, null),
                player.getSalary(), SeasonRules.FIRST_YEAR, null, "SHARED", SeasonRules.FIRST_YEAR))));
    }

    private static Ratings withSharedRatings(com.nbagm.entity.Player player, Ratings profile) {
        int rating = player.getRating();
        if (profile == null) {
            return new Ratings(rating, player.getPotential(), rating, rating, rating, rating, rating, rating,
                    rating, rating, rating, rating, rating);
        }
        return new Ratings(rating, player.getPotential(), profile.inside(), profile.midrange(),
                profile.threePoint(), profile.freeThrow(), profile.passing(), profile.dribbling(), profile.defense(),
                profile.rebounding(), profile.speed(), profile.offensiveIq(), profile.defensiveIq());
    }

    private static String nameKey(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFD).toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static long gameSalary(long salary, BigInteger payroll, long cap) {
        if (payroll.compareTo(BigInteger.valueOf(cap)) <= 0) return salary;
        return Math.max(1, BigInteger.valueOf(salary).multiply(BigInteger.valueOf(cap - ClubBudget.MAX_ROSTER))
                .divide(payroll).longValueExact());
    }
}
