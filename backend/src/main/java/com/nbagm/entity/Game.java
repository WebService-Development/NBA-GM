package com.nbagm.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 경기 한 판. 지금은 생성 직후 바로 진행하지만, 상태를 SCHEDULED/FINISHED로 두어
 * 나중에 시즌 일정 생성기가 미리 만든 경기도 같은 finish()로 진행할 수 있게 한다.
 * 승패는 저장하지 않고 점수에서 계산한다.
 */
@Entity
@Table(indexes = {
        @Index(name = "idx_game_home_team", columnList = "home_team_id"),
        @Index(name = "idx_game_away_team", columnList = "away_team_id")
})
public class Game {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "home_team_id")
    private Team homeTeam;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "away_team_id")
    private Team awayTeam;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GameStatus status;

    private Integer homeScore;
    private Integer awayScore;
    private Integer homeRating;     // 경기 당시 팀 전력 (트레이드 후에도 기록으로 남는다)
    private Integer awayRating;
    private Integer overtimes;
    private Long simulationSeed;    // 같은 seed면 같은 결과 (재현·디버깅용)
    private Instant playedAt;          // UTC (TradeRecord.tradedAt과 같은 방식)

    protected Game() {}

    public Game(Team homeTeam, Team awayTeam) {
        if (homeTeam.getId().equals(awayTeam.getId())) {
            throw new IllegalArgumentException("같은 팀끼리는 경기할 수 없습니다.");
        }
        this.homeTeam = homeTeam;
        this.awayTeam = awayTeam;
        this.status = GameStatus.SCHEDULED;
    }

    public void finish(int homeScore, int awayScore, int homeRating, int awayRating, int overtimes, long seed) {
        if (status == GameStatus.FINISHED) {
            throw new IllegalStateException("이미 끝난 경기입니다.");
        }
        if (homeScore == awayScore) {
            throw new IllegalArgumentException("농구 경기는 무승부가 없습니다.");
        }
        this.homeScore = homeScore;
        this.awayScore = awayScore;
        this.homeRating = homeRating;
        this.awayRating = awayRating;
        this.overtimes = overtimes;
        this.simulationSeed = seed;
        this.playedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        this.status = GameStatus.FINISHED;
    }

    public Team getWinner() {
        if (status != GameStatus.FINISHED) return null;
        return homeScore > awayScore ? homeTeam : awayTeam;
    }

    public Long getId() { return id; }
    public Team getHomeTeam() { return homeTeam; }
    public Team getAwayTeam() { return awayTeam; }
    public GameStatus getStatus() { return status; }
    public Integer getHomeScore() { return homeScore; }
    public Integer getAwayScore() { return awayScore; }
    public Integer getHomeRating() { return homeRating; }
    public Integer getAwayRating() { return awayRating; }
    public Integer getOvertimes() { return overtimes; }
    public Long getSimulationSeed() { return simulationSeed; }
    public Instant getPlayedAt() { return playedAt; }
}
