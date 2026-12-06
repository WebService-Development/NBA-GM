package com.nbagm.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record TradeRequest(
        @NotNull @Positive Long teamId,
        @NotNull @Positive Long partnerTeamId,
        @NotEmpty @Size(max = 15) List<@NotNull @Positive Long> outgoingPlayerIds,
        @NotEmpty @Size(max = 15) List<@NotNull @Positive Long> incomingPlayerIds
) {}
