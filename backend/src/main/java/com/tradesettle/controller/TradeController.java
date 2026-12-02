package com.tradesettle.controller;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.tradesettle.dto.TradeRequest;
import com.tradesettle.dto.TradeResponse;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.security.JwtClaims;
import com.tradesettle.service.TradeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/trades")
@Tag(name = "Trades", description = "Trade placement and history")
public class TradeController {

    private final TradeService tradeService;

    public TradeController(TradeService tradeService) {
        this.tradeService = tradeService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Place a trade")
    public TradeResponse placeTrade(@AuthenticationPrincipal JwtClaims principal,
                                     @Valid @RequestBody TradeRequest request) {
        return tradeService.placeTrade(principal.userId(), request);
    }

    @GetMapping
    @Operation(summary = "List my trades", description = "Optional date, symbol and status filters, with pagination")
    public Page<TradeResponse> listTrades(@AuthenticationPrincipal JwtClaims principal,
                                           @RequestParam(required = false)
                                           @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                                           @RequestParam(required = false) String symbol,
                                           @RequestParam(required = false) TradeStatus status,
                                           Pageable pageable) {
        return tradeService.listTrades(principal.userId(), date, symbol, status, pageable);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one of my trades by id")
    public TradeResponse getTradeById(@AuthenticationPrincipal JwtClaims principal, @PathVariable Long id) {
        return tradeService.getTradeById(principal.userId(), id);
    }
}
