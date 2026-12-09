package com.nbagm.league.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Id;

@Entity(name = "LeagueCatalogTeam")
@Table(name = "league_team")
public class Team {
    @Id
    private String code;
    private String name;
    private String conference;

    protected Team() {}

    public Team(String code, String name, String conference) {
        this.code = code;
        this.name = name;
        this.conference = conference;
    }

    public String getCode() { return code; }
    public String getName() { return name; }
    public String getConference() { return conference; }
}
