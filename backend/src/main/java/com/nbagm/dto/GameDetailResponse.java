package com.nbagm.dto;

import java.util.List;

public record GameDetailResponse(
        GameResponse game,
        List<PlayerGameStatResponse> homeStats,
        List<PlayerGameStatResponse> awayStats
) {}
