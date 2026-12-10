package com.nbagm.league.service;

import com.nbagm.league.entity.GamePick;
import com.nbagm.league.entity.GamePlayer;
import com.nbagm.league.entity.SaveGame;
import com.nbagm.league.entity.Offseason;
import com.nbagm.league.entity.SeasonPhase;
import com.nbagm.league.repository.*;
import com.nbagm.league.season.SeasonRules;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class LeagueGameService {
    private final LeagueCatalogTeamRepository teams;
    private final OpeningRoster openingRoster;
    private final DraftPickRepository picks;
    private final CatalogVersionRepository catalog;
    private final SaveGameRepository saves;
    private final GamePlayerRepository gamePlayers;
    private final GamePickRepository gamePicks;
    private final LineupService lineups;
    private final SeasonInitializer seasons;
    private final OffseasonRepository offseasons;

    public LeagueGameService(LeagueCatalogTeamRepository teams, OpeningRoster openingRoster, DraftPickRepository picks,
                       CatalogVersionRepository catalog, SaveGameRepository saves,
                       GamePlayerRepository gamePlayers, GamePickRepository gamePicks,
                             LineupService lineups, SeasonInitializer seasons, OffseasonRepository offseasons) {
        this.teams = teams;
        this.openingRoster = openingRoster;
        this.picks = picks;
        this.catalog = catalog;
        this.saves = saves;
        this.gamePlayers = gamePlayers;
        this.gamePicks = gamePicks;
        this.lineups = lineups;
        this.seasons = seasons;
        this.offseasons = offseasons;
    }

    public boolean ready() {
        return catalog.existsById("opening");
    }

    public CatalogStatus catalogStatus() {
        return catalog.findById("opening").map(version -> new CatalogStatus(true, version.getDataKind(), version.getSource()))
                .orElseGet(() -> new CatalogStatus(false, null, null));
    }

    public record CatalogStatus(boolean ready, String dataKind, String source) {}

    public static void requirePlaying(SaveGame save) {
        if (save.isFinished()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "네 시즌을 마친 저장입니다. 이전 기록을 조회할 수 있습니다.");
        }
    }

    @Transactional
    public SaveGame create(String key) {
        return create(key, null, false);
    }

    @Transactional
    public SaveGame create(String key, String teamCode) {
        return create(key, teamCode, false);
    }

    @Transactional
    public SaveGame create(String key, String teamCode, boolean practice) {
        String owner = ownerHash(key);
        if (!ready()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "선수 데이터 준비가 끝난 뒤 새 게임을 시작하세요.");
        }

        var teamList = teams.findAll();
        var team = teamCode == null ? teamList.get(ThreadLocalRandom.current().nextInt(teamList.size()))
                : teams.findById(teamCode).orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "선택한 구단을 확인하세요."));
        var save = saves.save(new SaveGame(owner, team.getCode(), practice));
        var savedPlayers = gamePlayers.saveAllAndFlush(openingRoster.snapshot(save, teamList));
        lineups.configureAll(save, savedPlayers);
        gamePicks.saveAll(picks.findAll().stream().map(pick -> new GamePick(save, pick)).toList());
        seasons.ensureInitialized(save);
        if (practice) {
            // Start at the 2019 draft without creating or simulating a regular season.
            var draftDay = SeasonRules.forYear(save.getSeasonEndYear()).draftDay();
            save.advanceTo(draftDay);
            save.setSeasonPhase(SeasonPhase.OFFSEASON);
            offseasons.save(new Offseason(save, null, null, draftDay));
        }
        return save;
    }

    public List<SaveGame> list(String key) {
        return saves.findByOwnerHashOrderByCreatedAtDesc(ownerHash(key));
    }

    @Transactional(readOnly = true)
    public GameView load(String key, UUID id) {
        var save = ownedSave(key, id);
        var roster = roster(save, save.getTeamCode());
        return new GameView(save, roster.roster(), roster.payroll(), roster.salaryCap());
    }

    @Transactional(readOnly = true)
    public TeamRosterView teamRoster(String key, UUID id, String teamCode) {
        var save = ownedSave(key, id);
        if (!teams.existsById(teamCode)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "구단을 찾을 수 없습니다.");
        return roster(save, teamCode);
    }

    private SaveGame ownedSave(String key, UUID id) {
        return saves.findByIdAndOwnerHash(id, ownerHash(key))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "저장된 게임을 찾을 수 없습니다."));
    }

    private TeamRosterView roster(SaveGame save, String teamCode) {
        var roster = gamePlayers.findBySaveIdAndTeamCode(save.getId(), teamCode).stream()
                .map(GamePlayer::view).sorted(Comparator.comparing(GamePlayer.View::name)).toList();
        return new TeamRosterView(teamCode, roster, roster.stream().mapToLong(GamePlayer.View::salary).sum(),
                SeasonRules.forYear(save.rosterSeasonEndYear()).salaryCap());
    }

    public record GameView(SaveGame save, List<GamePlayer.View> roster, long payroll, long salaryCap) {}
    public record TeamRosterView(String teamCode, List<GamePlayer.View> roster, long payroll, long salaryCap) {}

    public static String ownerHash(String key) {
        if (key == null || key.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인 후 리그를 열어 주세요.");
        }
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(key.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
