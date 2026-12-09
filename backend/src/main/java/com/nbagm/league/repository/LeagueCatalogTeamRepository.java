package com.nbagm.league.repository;

import com.nbagm.league.entity.Team;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeagueCatalogTeamRepository extends JpaRepository<Team, String> {}
