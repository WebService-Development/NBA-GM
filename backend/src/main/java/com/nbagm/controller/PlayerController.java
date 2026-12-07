package com.nbagm.controller;

import com.nbagm.dto.PlayerRequest;
import com.nbagm.dto.PlayerResponse;
import com.nbagm.entity.Position;
import com.nbagm.service.PlayerService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/players")
public class PlayerController {
    private final PlayerService playerService;

    public PlayerController(PlayerService playerService) {
        this.playerService = playerService;
    }

    @GetMapping
    public List<PlayerResponse> findAll(@RequestParam(required = false) String name,
                                        @RequestParam(required = false) Position position,
                                        @RequestParam(required = false) Long teamId,
                                        @RequestParam(required = false) String sort,
                                        @RequestParam(required = false) String direction) {
        return playerService.search(name, position, teamId, sort, direction);
    }

    @GetMapping("/{id}")
    public PlayerResponse findById(@PathVariable Long id) {
        return playerService.findById(id);
    }

    @GetMapping("/search")
    public List<PlayerResponse> search(@RequestParam(required = false) String name,
                                       @RequestParam(required = false) Position position,
                                       @RequestParam(required = false) Long teamId,
                                       @RequestParam(required = false) String sort,
                                       @RequestParam(required = false) String direction) {
        return findAll(name, position, teamId, sort, direction);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlayerResponse create(@Valid @RequestBody PlayerRequest request) {
        return playerService.create(request);
    }

    @PutMapping("/{id}")
    public PlayerResponse update(@PathVariable Long id, @Valid @RequestBody PlayerRequest request) {
        return playerService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        playerService.delete(id);
    }
}
