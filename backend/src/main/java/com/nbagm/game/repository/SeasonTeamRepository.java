package com.nbagm.game.repository;

import com.nbagm.game.entity.SeasonTeam;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface SeasonTeamRepository extends JpaRepository<SeasonTeam, Long> {
    List<SeasonTeam> findBySaveIdOrderByConferenceAscTeamCodeAsc(UUID saveId);
    List<SeasonTeam> findBySaveIdAndConference(UUID saveId, String conference);
    Optional<SeasonTeam> findBySaveIdAndTeamCode(UUID saveId, String teamCode);
    long countBySaveId(UUID saveId);
}
