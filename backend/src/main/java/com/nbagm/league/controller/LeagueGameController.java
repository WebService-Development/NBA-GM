package com.nbagm.league.controller;

import com.nbagm.league.entity.SaveGame;
import com.nbagm.controller.LogoResponses;
import com.nbagm.league.service.LeagueGameService;
import com.nbagm.league.service.SaveLogoService;
import com.nbagm.league.service.SeasonWriteGuard;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/league")
public class LeagueGameController {
    private final LeagueGameService service;
    private final SeasonWriteGuard writes;
    private final SaveLogoService logos;

    public LeagueGameController(LeagueGameService service, SeasonWriteGuard writes, SaveLogoService logos) {
        this.service = service;
        this.writes = writes;
        this.logos = logos;
    }

    @GetMapping("/catalog")
    public LeagueGameService.CatalogStatus catalog() {
        return service.catalogStatus();
    }

    @PostMapping("/saves")
    @ResponseStatus(HttpStatus.CREATED)
    public SaveGame create(java.security.Principal principal,
                           @RequestBody(required = false) CreateSave request) {
        return writes.run(principal.getName(), () -> service.create(principal.getName(),
                request == null ? null : request.teamCode(), request != null && request.practice()));
    }

    public record CreateSave(String teamCode, boolean practice) {}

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

    @PostMapping(value = "/saves/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SaveGame uploadLogo(java.security.Principal principal, @PathVariable UUID id,
                               @RequestParam("file") MultipartFile file) {
        return writes.run(id, () -> logos.upload(principal.getName(), id, file));
    }

    @DeleteMapping("/saves/{id}/logo")
    public SaveGame deleteLogo(java.security.Principal principal, @PathVariable UUID id) {
        return writes.run(id, () -> logos.delete(principal.getName(), id));
    }

    @GetMapping("/saves/{id}/logo")
    public ResponseEntity<Resource> logo(java.security.Principal principal, @PathVariable UUID id, WebRequest request) {
        return LogoResponses.of(logos.load(principal.getName(), id), false, request);
    }
}
