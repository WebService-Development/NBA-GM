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

    /** 경기 진행: 두 팀을 골라 한 판을 치르고 결과를 돌려준다. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GameDetailResponse play(@Valid @RequestBody GameRequest request) {
        return gameService.play(request);
    }

    /** 경기 결과 + 선수 기록 */
    @GetMapping("/{id}")
    public GameDetailResponse findById(@PathVariable Long id) {
        return gameService.findById(id);
    }

    /** 경기 목록 (최신순). teamId를 주면 그 팀의 홈·원정 경기만 */
    @GetMapping
    public List<GameResponse> findAll(@RequestParam(required = false) Long teamId) {
        return gameService.findAll(teamId);
    }
}
