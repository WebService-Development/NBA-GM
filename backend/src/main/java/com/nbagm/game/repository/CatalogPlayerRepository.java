package com.nbagm.game.repository;

import com.nbagm.game.entity.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CatalogPlayerRepository extends JpaRepository<Player, String> {
    List<Player> findByEntryTypeAndEntryYearOrderById(String type, int year);
}
