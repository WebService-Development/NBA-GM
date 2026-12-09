package com.nbagm.dto;

import com.nbagm.entity.Conference;
import com.nbagm.entity.Team;

public record TeamResponse(
        Long id,
        String name,
        String abbreviation,
        Conference conference,
        String logoUrl
) {
    public static TeamResponse from(Team team) {
        String logoUrl = team.getLogoFile() == null ? null : "/api/teams/" + team.getId() + "/logo";
        return new TeamResponse(team.getId(), team.getName(), team.getAbbreviation(), team.getConference(), logoUrl);
    }
}
