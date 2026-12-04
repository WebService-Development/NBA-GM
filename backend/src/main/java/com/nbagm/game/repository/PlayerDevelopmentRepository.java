package com.nbagm.game.repository;

import com.nbagm.game.entity.PlayerDevelopment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PlayerDevelopmentRepository extends JpaRepository<PlayerDevelopment, Long> {
    @EntityGraph(attributePaths = {"player", "player.source"})
    List<PlayerDevelopment> findByOffseasonIdOrderById(Long offseasonId);
}
