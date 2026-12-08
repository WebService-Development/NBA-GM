package com.nbagm.controller;

import com.nbagm.dto.PlayerResponse;
import com.nbagm.dto.StoredFileResponse;
import com.nbagm.dto.TeamResponse;
import com.nbagm.service.PlayerService;
import com.nbagm.service.TeamLogoService;
import com.nbagm.service.TeamService;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/teams")
public class TeamController {
    private final TeamService teamService;
    private final PlayerService playerService;
    private final TeamLogoService teamLogoService;

    public TeamController(TeamService teamService, PlayerService playerService, TeamLogoService teamLogoService) {
        this.teamService = teamService;
        this.playerService = playerService;
        this.teamLogoService = teamLogoService;
    }

    @GetMapping
    public List<TeamResponse> findAll() {
        return teamService.findAll();
    }

    @GetMapping("/{id}/players")
    public List<PlayerResponse> findPlayers(@PathVariable Long id) {
        return playerService.findByTeam(id);
    }

    @PostMapping(value = "/{id}/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StoredFileResponse uploadLogo(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return teamLogoService.upload(id, file);
    }
}
