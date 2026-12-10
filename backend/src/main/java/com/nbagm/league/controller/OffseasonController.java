package com.nbagm.league.controller;

import com.nbagm.league.service.DraftService;
import com.nbagm.league.service.OffseasonService;
import com.nbagm.league.service.PlayerDevelopmentService;
import com.nbagm.league.service.RookieContractService;
import com.nbagm.league.service.SeasonWriteGuard;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/league/saves/{saveId}/offseason")
public class OffseasonController {
    private final OffseasonService offseasons;
    private final DraftService draft;
    private final RookieContractService rookieContracts;
    private final SeasonWriteGuard writes;

    public OffseasonController(OffseasonService offseasons, DraftService draft, RookieContractService rookieContracts,
                               SeasonWriteGuard writes) {
        this.offseasons = offseasons;
        this.draft = draft;
        this.rookieContracts = rookieContracts;
        this.writes = writes;
    }

    @GetMapping
    public OffseasonService.Dashboard dashboard(java.security.Principal principal,
                                               @PathVariable UUID saveId) {
        return offseasons.dashboard(principal.getName(), saveId);
    }

    @PostMapping
    public OffseasonService.Dashboard begin(java.security.Principal principal,
                                           @PathVariable UUID saveId) {
        return offseasons.begin(principal.getName(), saveId);
    }

    @GetMapping("/development")
    public List<PlayerDevelopmentService.DevelopmentView> development(
            java.security.Principal principal,
            @PathVariable UUID saveId, @RequestParam int year) {
        return offseasons.progress(principal.getName(), saveId, year);
    }

    @GetMapping("/entrants")
    public OffseasonService.Entrants entrants(java.security.Principal principal,
                                               @PathVariable UUID saveId, @RequestParam int year) {
        return offseasons.entrants(principal.getName(), saveId, year);
    }

    @GetMapping("/draft")
    public DraftService.DraftView draft(java.security.Principal principal,
                                         @PathVariable UUID saveId, @RequestParam(required = false) Integer year) {
        return draft.view(principal.getName(), saveId, year);
    }

    @PostMapping("/lottery")
    public DraftService.DraftView lottery(java.security.Principal principal,
                                           @PathVariable UUID saveId) {
        return draft.lottery(principal.getName(), saveId);
    }

    @PostMapping("/draft/pick")
    public DraftService.DraftView pick(java.security.Principal principal,
                                        @PathVariable UUID saveId, @RequestBody DraftService.PickRequest request) {
        return draft.select(principal.getName(), saveId, request);
    }

    @PostMapping("/draft/advance")
    public DraftService.DraftView advance(java.security.Principal principal,
                                           @PathVariable UUID saveId, @RequestBody DraftAdvance request) {
        return draft.advance(principal.getName(), saveId, request.mode());
    }

    @PostMapping("/rights/{rightId}/sign")
    public DraftService.RightView sign(java.security.Principal principal,
                                       @PathVariable UUID saveId, @PathVariable Long rightId) {
        return rookieContracts.resolve(principal.getName(), saveId, rightId, true);
    }

    @PostMapping("/rights/{rightId}/renounce")
    public DraftService.RightView renounce(java.security.Principal principal,
                                           @PathVariable UUID saveId, @PathVariable Long rightId) {
        return rookieContracts.resolve(principal.getName(), saveId, rightId, false);
    }

    @PostMapping("/prepare")
    public OffseasonService.Dashboard prepare(java.security.Principal principal,
                                               @PathVariable UUID saveId,
                                               @RequestParam(defaultValue = "false") boolean includeUser) {
        return writes.run(saveId, () -> offseasons.prepare(principal.getName(), saveId, includeUser));
    }

    @PostMapping("/prepare-user")
    public OffseasonService.Dashboard prepareUser(java.security.Principal principal,
                                                 @PathVariable UUID saveId) {
        return writes.run(saveId, () -> offseasons.prepareUser(principal.getName(), saveId));
    }

    @PostMapping("/start-next")
    public OffseasonService.Dashboard startNext(java.security.Principal principal,
                                                 @PathVariable UUID saveId) {
        return writes.run(saveId, () -> offseasons.startNextSeason(principal.getName(), saveId));
    }

    public record DraftAdvance(DraftService.AdvanceMode mode) {}
}
