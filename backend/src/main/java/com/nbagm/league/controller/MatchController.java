package com.nbagm.league.controller;

import com.nbagm.league.entity.MatchType;
import com.nbagm.league.service.MatchService;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/league/saves/{saveId}")
public class MatchController {
    private final MatchService service;

    public MatchController(MatchService service) { this.service = service; }

    @GetMapping("/matchup")
    public MatchService.MatchupView matchup(java.security.Principal principal,
                                            @PathVariable UUID saveId, @RequestParam String opponent) {
        return service.matchup(principal.getName(), saveId, opponent);
    }

    @PutMapping("/lineup")
    public MatchService.MatchupView lineup(java.security.Principal principal,
                                           @PathVariable UUID saveId,
                                           @RequestBody MatchService.LineupRequest request) {
        return service.updateLineup(principal.getName(), saveId, request);
    }

    @PutMapping("/tactic")
    public MatchService.TacticView tactic(java.security.Principal principal,
                                          @PathVariable UUID saveId,
                                          @RequestBody MatchService.TacticRequest request) {
        return service.updateTactic(principal.getName(), saveId, request);
    }

    @PostMapping("/lineup/auto")
    public MatchService.MatchupView auto(java.security.Principal principal,
                                         @PathVariable UUID saveId, @RequestBody MatchService.AutoLineupRequest request) {
        return service.autoLineup(principal.getName(), saveId, request);
    }

    @GetMapping("/lineup/needs")
    public MatchService.LineupNeeds needs(java.security.Principal principal,
                                          @PathVariable UUID saveId) {
        return service.lineupNeeds(principal.getName(), saveId);
    }

    @PostMapping("/matches")
    public MatchService.MatchView simulate(java.security.Principal principal,
                                           @PathVariable UUID saveId,
                                           @RequestBody MatchService.SimulateRequest request) {
        return service.simulate(principal.getName(), saveId, request);
    }

    @GetMapping("/matches")
    public List<MatchService.MatchSummary> list(
            java.security.Principal principal,
            @PathVariable UUID saveId) {
        return service.list(principal.getName(), saveId);
    }

    @GetMapping("/matches/{matchId}")
    public MatchService.MatchView detail(java.security.Principal principal,
                                         @PathVariable UUID saveId, @PathVariable UUID matchId) {
        return service.detail(principal.getName(), saveId, matchId);
    }

    @GetMapping("/matches/history")
    public MatchService.MatchHistory history(java.security.Principal principal,
            @PathVariable UUID saveId, @RequestParam(required = false) Integer year,
            @RequestParam(required = false) String team, @RequestParam(required = false) MatchType type,
            @RequestParam(defaultValue = "desc") String sort, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return service.history(principal.getName(), saveId, year, team, type, sort, page, size);
    }
}
