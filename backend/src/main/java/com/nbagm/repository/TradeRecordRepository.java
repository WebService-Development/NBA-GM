package com.nbagm.repository;

import com.nbagm.entity.TradeRecord;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TradeRecordRepository extends JpaRepository<TradeRecord, Long> {
    List<TradeRecord> findTop10ByTeamIdOrPartnerTeamIdOrderByIdDesc(Long teamId, Long partnerTeamId);
}
