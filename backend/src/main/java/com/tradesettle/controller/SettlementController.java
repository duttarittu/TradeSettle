package com.tradesettle.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.tradesettle.dto.ClientObligationResponse;
import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.SettlementMode;
import com.tradesettle.service.SettlementService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/api/settlement")
@Tag(name = "Settlement", description = "EOD settlement runs and client obligations")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping("/run")
    @Operation(summary = "Run EOD settlement for a date",
            description = "Settles every PENDING trade for the date; rejects a date that has already been run")
    public SettlementRunResponse run(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "PARALLEL") SettlementMode mode) {
        return settlementService.runSettlement(date, mode);
    }

    @GetMapping("/runs/{date}")
    @Operation(summary = "Get a settlement run by date")
    public SettlementRunResponse getRun(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return settlementService.getRun(date);
    }

    @GetMapping("/obligations")
    @Operation(summary = "Get each client's obligation for a settlement date")
    public List<ClientObligationResponse> getObligations(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return settlementService.getObligations(date);
    }
}
