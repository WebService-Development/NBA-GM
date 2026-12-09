package com.nbagm.league.controller;

import com.nbagm.league.entity.ContractActivity;
import com.nbagm.league.market.ContractTerms;
import com.nbagm.league.service.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/league/saves/{saveId}/market")
public class MarketController {
    private final MarketStateService market;
    private final LeagueTradeService trades;
    private final FreeAgencyService freeAgency;
    private final PlayerContractService contracts;

    public MarketController(MarketStateService market, LeagueTradeService trades, FreeAgencyService freeAgency,
                            PlayerContractService contracts) {
        this.market = market;
        this.trades = trades;
        this.freeAgency = freeAgency;
        this.contracts = contracts;
    }

    @GetMapping("/finances")
    public MarketStateService.FinanceView finances(java.security.Principal principal,
                                                   @PathVariable UUID saveId) {
        return market.finances(principal.getName(), saveId);
    }

    @GetMapping("/trade-options")
    public LeagueTradeService.TradeOptions options(java.security.Principal principal,
                                              @PathVariable UUID saveId, @RequestParam String partner) {
        return trades.options(principal.getName(), saveId, partner);
    }

    @PostMapping("/trades/preview")
    public LeagueTradeService.TradePreview preview(java.security.Principal principal,
                                              @PathVariable UUID saveId,
                                              @RequestBody LeagueTradeService.TradeRequest request) {
        return trades.preview(principal.getName(), saveId, request);
    }

    @PostMapping("/trades")
    public LeagueTradeService.TradeResult trade(java.security.Principal principal,
                                          @PathVariable UUID saveId,
                                          @RequestBody LeagueTradeService.TradeRequest request) {
        return trades.submit(principal.getName(), saveId, request);
    }

    @GetMapping("/trades")
    public List<LeagueTradeService.TradeView> trades(java.security.Principal principal,
                                              @PathVariable UUID saveId) {
        return trades.history(principal.getName(), saveId);
    }

    @GetMapping("/free-agents")
    public FreeAgencyService.MarketView freeAgents(java.security.Principal principal,
                                                  @PathVariable UUID saveId, @RequestParam(required = false) String position,
                                                  @RequestParam(defaultValue = "OVERALL") FreeAgencyService.AgentSort sort,
                                                  @RequestParam(required = false) String search) {
        return freeAgency.board(principal.getName(), saveId, position, sort, search);
    }

    @PutMapping("/free-agents/{playerId}/offer")
    public FreeAgencyService.ContestView offer(java.security.Principal principal,
                                               @PathVariable UUID saveId, @PathVariable Long playerId,
                                               @RequestBody ContractTerms terms) {
        return freeAgency.offer(principal.getName(), saveId, playerId, terms);
    }

    @DeleteMapping("/free-agents/{playerId}/offer")
    public FreeAgencyService.ContestView cancel(java.security.Principal principal,
                                                @PathVariable UUID saveId, @PathVariable Long playerId) {
        return freeAgency.cancel(principal.getName(), saveId, playerId);
    }

    @PostMapping("/roster/{playerId}/release")
    public ContractActivity.View release(java.security.Principal principal,
                                         @PathVariable UUID saveId, @PathVariable Long playerId) {
        return contracts.release(principal.getName(), saveId, playerId);
    }

    @PostMapping("/roster/{playerId}/renew")
    public ContractActivity.View renew(java.security.Principal principal,
                                       @PathVariable UUID saveId, @PathVariable Long playerId,
                                       @RequestBody ContractTerms terms) {
        return contracts.renew(principal.getName(), saveId, playerId, terms);
    }

    @GetMapping("/contracts")
    public List<ContractActivity.View> contracts(java.security.Principal principal,
                                                  @PathVariable UUID saveId) {
        return contracts.history(principal.getName(), saveId);
    }

}
