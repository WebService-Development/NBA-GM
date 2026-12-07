package com.nbagm.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** seed를 주면 같은 결과를 재현할 수 있다. 생략하면 서버가 무작위로 정한다. */
public record GameRequest(
        @NotNull @Positive Long homeTeamId,
        @NotNull @Positive Long awayTeamId,
        Long seed
) {}
