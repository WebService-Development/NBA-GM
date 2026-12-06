package com.nbagm.entity;

import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OrderColumn;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
public class TradeRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long teamId;
    @Column(nullable = false)
    private Long partnerTeamId;
    @Column(nullable = false)
    private String teamName;
    @Column(nullable = false)
    private String partnerTeamName;
    @Column(nullable = false)
    private Instant tradedAt;
    @ElementCollection
    @OrderColumn(name = "asset_order")
    private List<PlayerMovement> movements = new ArrayList<>();

    protected TradeRecord() {}

    public TradeRecord(Team team, Team partner, List<PlayerMovement> movements) {
        this.teamId = team.getId();
        this.teamName = team.getName();
        this.partnerTeamId = partner.getId();
        this.partnerTeamName = partner.getName();
        this.tradedAt = Instant.now();
        this.movements.addAll(movements);
    }

    public Long getId() { return id; }
    public Long getTeamId() { return teamId; }
    public Long getPartnerTeamId() { return partnerTeamId; }
    public String getTeamName() { return teamName; }
    public String getPartnerTeamName() { return partnerTeamName; }
    public Instant getTradedAt() { return tradedAt; }
    public List<PlayerMovement> getMovements() { return List.copyOf(movements); }

    @Embeddable
    public record PlayerMovement(Long playerId, String playerName, Long fromTeamId) {}
}
