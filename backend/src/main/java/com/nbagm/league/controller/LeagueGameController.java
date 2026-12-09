package com.nbagm.league.controller;

import com.nbagm.league.entity.SaveGame;
import com.nbagm.league.service.LeagueGameService;
import com.nbagm.league.service.SeasonWriteGuard;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/league")
public class LeagueGameController {
    private final LeagueGameService service;
    private final SeasonWriteGuard writes;

    public LeagueGameController(LeagueGameService service, SeasonWriteGuard writes) {
        this.service = service;
        this.writes = writes;
    }

    @GetMapping("/catalog")
    public LeagueGameService.CatalogStatus catalog() {
        return service.catalogStatus();
    }

    @PostMapping("/saves")
    @ResponseStatus(HttpStatus.CREATED)
    public SaveGame create(java.security.Principal principal,
                           @RequestBody(required = false) CreateSave request) {
        return writes.run(() -> service.create(principal.getName(), request == null ? null : request.teamCode()));
    }

    public record CreateSave(String teamCode) {}

    @GetMapping("/saves")
    public List<SaveGame> list(java.security.Principal principal) {
        return service.list(principal.getName());
    }

    @GetMapping("/saves/{id}")
    public LeagueGameService.GameView load(java.security.Principal principal,
                                    @PathVariable UUID id) {
        return service.load(principal.getName(), id);
    }

    @GetMapping("/saves/{id}/roster")
    public LeagueGameService.TeamRosterView roster(java.security.Principal principal,
                                             @PathVariable UUID id, @RequestParam String team) {
        return service.teamRoster(principal.getName(), id, team);
    }
}
