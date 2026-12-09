package com.nbagm.league.repository;

import com.nbagm.league.entity.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LeagueCatalogPlayerRepository extends JpaRepository<Player, String> {
    List<Player> findByEntryTypeAndEntryYearOrderById(String type, int year);
}
