package com.nbagm.league.controller;

import com.nbagm.league.entity.MatchType;
import com.nbagm.league.service.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/league/saves/{saveId}/season")
public class SeasonController {
    private final SeasonService seasons;
    private final PlayerStatisticsService playerStats;
    private final GameArchiveService archive;
    private final SeasonWriteGuard writes;

    public SeasonController(SeasonService seasons, PlayerStatisticsService playerStats, GameArchiveService archive,
                            SeasonWriteGuard writes) {
        this.seasons = seasons; this.playerStats = playerStats;
        this.archive = archive;
        this.writes = writes;
    }

    @GetMapping("/final-results")
    public GameArchiveService.Summary finalResults(java.security.Principal principal,
                                                   @PathVariable UUID saveId) {
        return archive.summary(principal.getName(), saveId);
    }

    @GetMapping
    public SeasonService.Dashboard dashboard(java.security.Principal principal,
                                             @PathVariable UUID saveId) {
        return seasons.dashboard(principal.getName(), saveId);
    }

    @GetMapping("/schedule")
    public List<SeasonService.ScheduleGameView> schedule(
            java.security.Principal principal,
            @PathVariable UUID saveId, @RequestParam(required = false) String team,
            @RequestParam(required = false) MatchType type, @RequestParam(required = false) Integer year) {
        return seasons.schedule(principal.getName(), saveId, team, type, year);
    }

    @GetMapping("/standings")
    public Map<String, List<StandingsService.StandingView>> standings(
            java.security.Principal principal,
            @PathVariable UUID saveId, @RequestParam(required = false) Integer year) {
        return seasons.standings(principal.getName(), saveId, year);
    }

    @GetMapping("/player-stats")
    public List<PlayerStatisticsService.PlayerSeasonStat> playerStats(
            java.security.Principal principal,
            @PathVariable UUID saveId,
            @RequestParam(defaultValue = "REGULAR_SEASON") MatchType type,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "POINTS") String sort,
            @RequestParam(required = false) Integer year) {
        return playerStats.statistics(saveId, seasons.seasonYear(principal.getName(), saveId, year), type, search, sort);
    }

    @GetMapping("/career-stats")
    public List<PlayerStatisticsService.PlayerSeasonStat> careerStats(
            java.security.Principal principal, @PathVariable UUID saveId,
            @RequestParam(defaultValue = "REGULAR_SEASON") MatchType type,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "POINTS") String sort) {
        return playerStats.career(saveId, seasons.seasonYear(principal.getName(), saveId, null), type, search, sort);
    }

    @PostMapping("/advance")
    public SeasonService.Dashboard advance(java.security.Principal principal,
                                           @PathVariable UUID saveId,
                                           @RequestBody SeasonService.AdvanceRequest request) {
        return writes.run(saveId, () -> seasons.advance(principal.getName(), saveId, request));
    }

    @PostMapping("/games/{gameId}/simulate")
    public SeasonService.Dashboard simulate(java.security.Principal principal,
                                            @PathVariable UUID saveId, @PathVariable UUID gameId) {
        return writes.run(saveId, () -> seasons.simulateGame(principal.getName(), saveId, gameId));
    }

    @GetMapping("/playoffs")
    public List<SeasonService.SeriesView> playoffs(
            java.security.Principal principal,
            @PathVariable UUID saveId, @RequestParam(required = false) Integer year) {
        return seasons.playoffs(principal.getName(), saveId, year);
    }

    @PostMapping("/playoffs/series/{seriesId}/skip")
    public SeasonService.Dashboard skipSeries(
            java.security.Principal principal,
            @PathVariable UUID saveId, @PathVariable UUID seriesId) {
        return writes.run(saveId, () -> seasons.skipSeries(principal.getName(), saveId, seriesId));
    }

    @PostMapping("/playoffs/skip")
    public SeasonService.Dashboard skipPlayoffs(
            java.security.Principal principal,
            @PathVariable UUID saveId) {
        return writes.run(saveId, () -> seasons.skipPlayoffs(principal.getName(), saveId));
    }
}
