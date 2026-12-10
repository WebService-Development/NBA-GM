package com.nbagm.controller;

import com.nbagm.dto.PlayerResponse;
import com.nbagm.dto.StoredFileResponse;
import com.nbagm.dto.TeamResponse;
import com.nbagm.service.PlayerService;
import com.nbagm.service.TeamLogoService;
import com.nbagm.service.TeamService;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.context.request.WebRequest;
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

    @GetMapping("/{id}/logo")
    public ResponseEntity<Resource> downloadLogo(@PathVariable Long id,
                                                 @RequestParam(defaultValue = "false") boolean download,
                                                 WebRequest request) {
        return LogoResponses.of(teamLogoService.load(id), download, request);
    }

    @DeleteMapping("/{id}/logo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLogo(@PathVariable Long id) {
        teamLogoService.delete(id);
    }
}
