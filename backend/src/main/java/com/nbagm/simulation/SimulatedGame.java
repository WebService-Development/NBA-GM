package com.nbagm.simulation;

import java.util.List;

public record SimulatedGame(
        int homeScore,
        int awayScore,
        int homeRating,
        int awayRating,
        int overtimes,
        List<PlayerLine> homeLines,
        List<PlayerLine> awayLines
) {
    public record PlayerLine(Long playerId, boolean starter, int minutes, int points, int rebounds, int assists) {}
}
