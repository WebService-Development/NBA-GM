package com.nbagm.league.repository;

import com.nbagm.league.entity.LeagueTradeRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface LeagueTradeRecordRepository extends JpaRepository<LeagueTradeRecord, Long> {
    List<LeagueTradeRecord> findBySaveIdOrderByGameDateDescIdDesc(UUID saveId);
    List<LeagueTradeRecord> findBySaveIdAndSeasonEndYearAndAutomaticTrueOrderByGameDateDescIdDesc(
            UUID saveId, int seasonEndYear);
}
