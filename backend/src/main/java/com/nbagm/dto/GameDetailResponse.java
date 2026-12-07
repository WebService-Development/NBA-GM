package com.nbagm.dto;

import java.util.List;

/** 경기 결과 + 양 팀 선수 기록 */
public record GameDetailResponse(
        GameResponse game,
        List<PlayerGameStatResponse> homeStats,
        List<PlayerGameStatResponse> awayStats
) {}
