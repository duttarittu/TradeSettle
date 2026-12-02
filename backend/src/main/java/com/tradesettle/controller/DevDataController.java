package com.tradesettle.controller;

import java.time.LocalDate;

import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tradesettle.dto.DevGenerateTradesResponse;
import com.tradesettle.service.DevDataService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

// @Profile("dev") means this bean - and therefore this endpoint - doesn't exist
// at all outside the dev profile; a request to it in any other profile gets the
// same 404 as any other unmapped URL, not an exposed load-testing tool.
@RestController
@RequestMapping("/api/dev")
@Profile("dev")
@Tag(name = "Dev tools", description = "Load-testing helpers, dev profile only")
public class DevDataController {

    private final DevDataService devDataService;

    public DevDataController(DevDataService devDataService) {
        this.devDataService = devDataService;
    }

    @PostMapping("/generate-trades")
    @Operation(summary = "Generate test users and PENDING trades for a settlement date",
            description = "Dev-only load generator, for comparing PARALLEL vs SEQUENTIAL settlement timing")
    public DevGenerateTradesResponse generateTrades(
            @RequestParam int users,
            @RequestParam int tradesPerUser,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return devDataService.generateTrades(users, tradesPerUser, date);
    }
}
