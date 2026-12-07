package com.nbagm.simulation;

import java.util.List;

/** 엔진 계산 결과. 점수, 경기 당시 팀 전력, 연장 횟수, 선수별 기록. */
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
