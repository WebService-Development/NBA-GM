package com.nbagm.simulation;

public interface GameEngine {
    SimulatedGame play(SimulationTeam home, SimulationTeam away, long seed);
}
