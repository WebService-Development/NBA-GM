package com.nbagm.game.repository;

import com.nbagm.game.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogTeamRepository extends JpaRepository<Team, String> {}
