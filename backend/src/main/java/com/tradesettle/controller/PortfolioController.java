package com.tradesettle.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tradesettle.dto.PortfolioResponse;
import com.tradesettle.service.PortfolioService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/portfolio")
@Tag(name = "Portfolio", description = "Holdings and unrealised P&L")
public class PortfolioController {

    // Same stand-in for authentication as TradeController, until Day 4 wires up
    // Spring Security.
    private static final String USER_ID_HEADER = "X-User-Id";

    private final PortfolioService portfolioService;

    public PortfolioController(PortfolioService portfolioService) {
        this.portfolioService = portfolioService;
    }

    @GetMapping
    @Operation(summary = "Get my portfolio",
            description = "Holdings with current value and unrealised P&L, plus portfolio totals")
    public PortfolioResponse getPortfolio(@RequestHeader(USER_ID_HEADER) Long userId) {
        return portfolioService.getPortfolio(userId);
    }
}
