package com.nbagm.repository;

import com.nbagm.entity.Game;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 목록은 id 역순 = 경기 진행(등록) 순서의 역순이다. 경기는 생성과 동시에 진행되므로 id가 최신성의 기준이며,
 * playedAt(초 단위)보다 동점이 없고 PK 인덱스를 그대로 쓴다.
 */
public interface GameRepository extends JpaRepository<Game, Long> {
    // 팀 이름을 같이 가져와 목록 조회 시 N+1을 막는다
    @EntityGraph(attributePaths = {"homeTeam", "awayTeam"})
    @Query("select g from Game g where g.homeTeam.id = :teamId or g.awayTeam.id = :teamId order by g.id desc")
    List<Game> findByTeam(@Param("teamId") Long teamId);

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam"})
    List<Game> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"homeTeam", "awayTeam"})
    Optional<Game> findWithTeamsById(Long id);
}
