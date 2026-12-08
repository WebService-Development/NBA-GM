package com.nbagm.repository;

import com.nbagm.entity.Game;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GameRepository extends JpaRepository<Game, Long> {
    @EntityGraph(attributePaths = {"homeTeam", "awayTeam"})
    @Query("select g from Game g where g.homeTeam.id = :teamId or g.awayTeam.id = :teamId order by g.id desc")
    List<Game> findByTeam(@Param("teamId") Long teamId);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam"})
    List<Game> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam"})
    Optional<Game> findWithTeamsById(Long id);
}
