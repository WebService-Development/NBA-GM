package com.nbagm.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GameRequest(
        @NotNull @Positive Long homeTeamId,
        @NotNull @Positive Long awayTeamId,
        Long seed // 생략하면 랜덤
) {}
