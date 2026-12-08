package com.nbagm.dto;

import com.nbagm.entity.Game;
import com.nbagm.entity.GameStatus;
import com.nbagm.entity.Team;
import java.time.Instant;

public record GameResponse(
        Long id,
        GameStatus status,
        Long homeTeamId,
        String homeTeamName,
        Long awayTeamId,
        String awayTeamName,
        Integer homeScore,
        Integer awayScore,
        Long winnerTeamId,
        Integer homeRating,
        Integer awayRating,
        Integer overtimes,
        Instant playedAt
) {
    public static GameResponse from(Game game) {
        Team winner = game.getWinner();
        return new GameResponse(
                game.getId(),
                game.getStatus(),
                game.getHomeTeam().getId(),
                game.getHomeTeam().getName(),
                game.getAwayTeam().getId(),
                game.getAwayTeam().getName(),
                game.getHomeScore(),
                game.getAwayScore(),
                winner != null ? winner.getId() : null,
                game.getHomeRating(),
                game.getAwayRating(),
                game.getOvertimes(),
                game.getPlayedAt()
        );
    }
}
