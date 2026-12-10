package com.nbagm.repository;

import com.nbagm.entity.Player;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlayerRepository extends JpaRepository<Player, Long>, JpaSpecificationExecutor<Player> {
    @Override
    @EntityGraph(attributePaths = "team")
    List<Player> findAll(Specification<Player> specification, Sort sort);

    @EntityGraph(attributePaths = "team")
    List<Player> findByTeamId(Long teamId);

    long countByTeamId(Long teamId);

    List<Player> findByTeamIdInOrderByIdAsc(Collection<Long> teamIds);

    @Query("select p.id as id, t.id as teamId from Player p left join p.team t where p.id = :id")
    Optional<RosterMembership> findRosterMembership(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Player p where p.id = :id")
    Optional<Player> lockById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Player p where p.team.id in :teamIds order by p.id")
    List<Player> lockTradeRosters(@Param("teamIds") Collection<Long> teamIds);

    interface RosterMembership {
        Long getTeamId();
    }
}
