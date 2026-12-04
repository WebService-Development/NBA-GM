package com.nbagm.game.repository;

import com.nbagm.game.entity.TradeRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface TradeRecordRepository extends JpaRepository<TradeRecord, Long> {
    List<TradeRecord> findBySaveIdOrderByGameDateDescIdDesc(UUID saveId);
    List<TradeRecord> findBySaveIdAndSeasonEndYearAndAutomaticTrueOrderByGameDateDescIdDesc(
            UUID saveId, int seasonEndYear);
}
