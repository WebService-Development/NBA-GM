package com.nbagm.controller;

import com.nbagm.dto.GameDetailResponse;
import com.nbagm.dto.GameRequest;
import com.nbagm.dto.GameResponse;
import com.nbagm.service.GameService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/games")
public class GameController {
    private final GameService gameService;

    public GameController(GameService gameService) {
        this.gameService = gameService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameDetailResponse play(@Valid @RequestBody GameRequest request) {
        return gameService.play(request);
    }

    @GetMapping("/{id}")
    public GameDetailResponse findById(@PathVariable Long id) {
        return gameService.findById(id);
    }

    @GetMapping
    public List<GameResponse> findAll(@RequestParam(required = false) Long teamId) {
        return gameService.findAll(teamId);
    }
}
