package com.nbagm.league.repository;

import com.nbagm.league.entity.PlayerStat;
import com.nbagm.league.entity.MatchType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.UUID;

public interface PlayerStatRepository extends JpaRepository<PlayerStat, Long> {
    @EntityGraph(attributePaths = {"gamePlayer", "gamePlayer.source"})
    List<PlayerStat> findByMatchIdOrderByTeamCodeAscStarterDescPointsDesc(UUID matchId);

    @Query("""
            select s.gamePlayer.id as playerId, s.gamePlayer.source.name as playerName,
                   coalesce(s.gamePlayer.openingPosition, s.gamePlayer.source.position) as position, s.teamCode as teamCode,
                   sum(case when s.secondsPlayed > 0 then 1 else 0 end) as games,
                   sum(case when s.starter = true and s.secondsPlayed > 0 then 1 else 0 end) as starts,
                   sum(s.secondsPlayed) as seconds, sum(s.points) as points, sum(s.rebounds) as rebounds,
                   sum(s.assists) as assists, sum(s.steals) as steals, sum(s.blocks) as blocks,
                   sum(s.turnovers) as turnovers, sum(s.fieldGoalsMade) as fgm, sum(s.fieldGoalsAttempted) as fga,
                   sum(s.threePointersMade) as tpm, sum(s.threePointersAttempted) as tpa,
                   sum(s.freeThrowsMade) as ftm, sum(s.freeThrowsAttempted) as fta
            from PlayerStat s where s.match.save.id = :saveId
                 and s.match.seasonEndYear between :firstYear and :lastYear and s.match.matchType = :type
            group by s.gamePlayer.id, s.gamePlayer.source.name, s.gamePlayer.openingPosition,
                     s.gamePlayer.source.position, s.teamCode
            """)
    List<BoxScoreTotals> totals(@Param("saveId") UUID saveId, @Param("firstYear") int firstYear,
                                @Param("lastYear") int lastYear, @Param("type") MatchType type);

    interface BoxScoreTotals {
        Long getPlayerId();
        String getPlayerName();
        String getPosition();
        String getTeamCode();
        int getGames();
        int getStarts();
        int getSeconds();
        int getPoints();
        int getRebounds();
        int getAssists();
        int getSteals();
        int getBlocks();
        int getTurnovers();
        int getFgm();
        int getFga();
        int getTpm();
        int getTpa();
        int getFtm();
        int getFta();
    }

    @Query("""
            select s.gamePlayer.id as playerId, sum(s.secondsPlayed) as seconds, sum(s.points) as points,
                   sum(s.rebounds) as rebounds, sum(s.assists) as assists, sum(s.turnovers) as turnovers
            from PlayerStat s where s.match.save.id=:saveId and s.match.seasonEndYear=:year
                 and s.match.matchType=:type group by s.gamePlayer.id
            """)
    List<SeasonTotals> developmentTotals(@Param("saveId") UUID saveId, @Param("year") int year,
                                         @Param("type") MatchType type);

    interface SeasonTotals {
        Long getPlayerId();
        long getSeconds();
        long getPoints();
        long getRebounds();
        long getAssists();
        long getTurnovers();
    }
}
