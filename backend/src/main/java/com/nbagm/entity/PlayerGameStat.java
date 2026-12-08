package com.nbagm.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_player_game_stat", columnNames = {"game_id", "player_id"}),
        indexes = @Index(name = "idx_player_game_stat_player", columnList = "player_id"))
public class PlayerGameStat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id")
    private Game game;

    // 선수가 삭제돼도 기록은 남김
    @ManyToOne(fetch = FetchType.LAZY)
    @OnDelete(action = OnDeleteAction.SET_NULL)
    @JoinColumn(name = "player_id")
    private Player player;

    @Column(nullable = false, length = 50)
    private String playerName;

    // 경기 당시 소속 팀
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id")
    private Team team;

    @Column(nullable = false)
    private boolean starter;
    @Column(nullable = false)
    private int minutes;
    @Column(nullable = false)
    private int points;
    @Column(nullable = false)
    private int rebounds;
    @Column(nullable = false)
    private int assists;

    protected PlayerGameStat() {}

    public PlayerGameStat(Game game, Player player, Team team, boolean starter,
                          int minutes, int points, int rebounds, int assists) {
        this.game = game;
        this.player = player;
        this.playerName = player.getName();
        this.team = team;
        this.starter = starter;
        this.minutes = minutes;
        this.points = points;
        this.rebounds = rebounds;
        this.assists = assists;
    }

    public Long getId() { return id; }
    public Game getGame() { return game; }
    public Player getPlayer() { return player; }
    public String getPlayerName() { return playerName; }
    public Team getTeam() { return team; }
    public boolean isStarter() { return starter; }
    public int getMinutes() { return minutes; }
    public int getPoints() { return points; }
    public int getRebounds() { return rebounds; }
    public int getAssists() { return assists; }
}
