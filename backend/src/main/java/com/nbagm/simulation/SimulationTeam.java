package com.nbagm.simulation;

import java.util.List;

public record SimulationTeam(Long teamId, List<SimulationPlayer> players) {
    public SimulationTeam {
        players = List.copyOf(players);
    }
}
