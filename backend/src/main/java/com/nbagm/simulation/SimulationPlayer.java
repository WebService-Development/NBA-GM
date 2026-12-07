package com.nbagm.simulation;

import com.nbagm.entity.Position;

/** 엔진에 넘기는 선수 정보. Entity 대신 필요한 값만 담는다. */
public record SimulationPlayer(Long id, Position position, int rating) {}
