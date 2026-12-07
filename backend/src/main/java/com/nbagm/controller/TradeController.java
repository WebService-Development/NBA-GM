package com.nbagm.controller;

import com.nbagm.dto.TradeRequest;
import com.nbagm.service.TradeService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/trades")
public class TradeController {
    private final TradeService trades;

    public TradeController(TradeService trades) {
        this.trades = trades;
    }

    @GetMapping
    public List<TradeService.Result> recent(@RequestParam Long teamId) {
        return trades.recent(teamId);
    }

    @PostMapping("/preview")
    public TradeService.Preview preview(@Valid @RequestBody TradeRequest request) {
        return trades.preview(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TradeService.Result execute(@Valid @RequestBody TradeRequest request) {
        return trades.execute(request);
    }
}
