package com.nbagm.simulation;

/**
 * 두 팀의 선수 명단으로 경기 결과를 계산한다.
 * DB·Entity를 모르는 순수 계산 계층이라, 엔진을 바꿔도(예: 세부 능력치 엔진) Service는 그대로 둔다.
 */
public interface GameEngine {
    SimulatedGame play(SimulationTeam home, SimulationTeam away, long seed);
}
