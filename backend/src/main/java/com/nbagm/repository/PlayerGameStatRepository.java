package com.nbagm.repository;

import com.nbagm.entity.PlayerGameStat;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerGameStatRepository extends JpaRepository<PlayerGameStat, Long> {
    // 홈/원정 구분은 team으로 하고, 팀 안에서는 저장 순서(주전 → 벤치)대로
    List<PlayerGameStat> findByGameIdOrderByIdAsc(Long gameId);
}
