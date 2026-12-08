package com.nbagm.repository;

import com.nbagm.entity.PlayerGameStat;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerGameStatRepository extends JpaRepository<PlayerGameStat, Long> {
    List<PlayerGameStat> findByGameIdOrderByIdAsc(Long gameId);
}
