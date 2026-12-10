package com.nbagm.league.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.nbagm.entity.StoredFile;
import com.nbagm.league.season.SeasonRules;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Id;
import jakarta.persistence.Column;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "league_save_game")
public class SaveGame {
    @Id
    private UUID id;
    private String ownerHash;
    private String teamCode;
    private Instant createdAt;
    private LocalDate gameDate;
    private int seasonEndYear;
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    @Column(columnDefinition = "enum('COMPLETE','PLAYOFFS','REGULAR_SEASON')")
    private SeasonPhase seasonPhase;
    private Boolean offseasonActive;
    private Boolean practice;
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "logo_file_id")
    private StoredFile logoFile;

    protected SaveGame() {}

    public SaveGame(String ownerHash, String teamCode) {
        this(ownerHash, teamCode, false);
    }

    public SaveGame(String ownerHash, String teamCode, boolean practice) {
        id = UUID.randomUUID();
        this.ownerHash = ownerHash;
        this.teamCode = teamCode;
        this.practice = practice;
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        gameDate = LocalDate.of(2018, 10, 16);
        seasonEndYear = SeasonRules.FIRST_YEAR;
        seasonPhase = SeasonPhase.REGULAR_SEASON;
    }

    public UUID getId() { return id; }
    public String getTeamCode() { return teamCode; }
    public Instant getCreatedAt() { return createdAt; }
    public LocalDate getGameDate() { return gameDate; }
    public int getSeasonEndYear() { return seasonEndYear; }
    public boolean isPractice() { return Boolean.TRUE.equals(practice); }
    public SeasonPhase getSeasonPhase() {
        if (Boolean.TRUE.equals(offseasonActive)) return SeasonPhase.OFFSEASON;
        return seasonPhase == null ? SeasonPhase.REGULAR_SEASON : seasonPhase;
    }
    public int rosterSeasonEndYear() { return getSeasonPhase() == SeasonPhase.OFFSEASON ? seasonEndYear + 1 : seasonEndYear; }
    public boolean isFinished() { return seasonEndYear == SeasonRules.LAST_YEAR && getSeasonPhase() == SeasonPhase.COMPLETE; }
    public String getLogoUrl() { return logoFile == null ? null : "/api/league/saves/" + id + "/logo?v=" + logoFile.getId(); }
    public StoredFile logoFile() { return logoFile; }
    public void changeLogo(StoredFile file) { logoFile = file; }
    public void advanceTo(LocalDate date) { if (date.isAfter(gameDate)) gameDate = date; }
    public void setSeasonPhase(SeasonPhase phase) {
        offseasonActive = phase == SeasonPhase.OFFSEASON;
        seasonPhase = offseasonActive ? SeasonPhase.COMPLETE : phase;
    }
    public void startSeason(int year, LocalDate openingDay) {
        seasonEndYear = year;
        gameDate = openingDay;
        setSeasonPhase(SeasonPhase.REGULAR_SEASON);
    }
}
