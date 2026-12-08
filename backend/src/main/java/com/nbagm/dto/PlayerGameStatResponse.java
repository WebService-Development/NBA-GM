package com.nbagm.dto;

import com.nbagm.entity.PlayerGameStat;

public record PlayerGameStatResponse(
        Long playerId,
        String playerName,
        Long teamId,
        boolean starter,
        int minutes,
        int points,
        int rebounds,
        int assists
) {
    public static PlayerGameStatResponse from(PlayerGameStat stat) {
        return new PlayerGameStatResponse(
                stat.getPlayer() != null ? stat.getPlayer().getId() : null,
                stat.getPlayerName(),
                stat.getTeam().getId(),
                stat.isStarter(),
                stat.getMinutes(),
                stat.getPoints(),
                stat.getRebounds(),
                stat.getAssists()
        );
    }
}
