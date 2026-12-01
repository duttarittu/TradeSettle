package com.tradesettle.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.tradesettle.entity.SettlementMode;
import com.tradesettle.entity.SettlementStatus;

public record SettlementRunResponse(
        Long id,
        LocalDate settlementDate,
        SettlementStatus status,
        SettlementMode mode,
        Integer totalTrades,
        Integer settledTrades,
        Integer failedTrades,
        Instant startedAt,
        Instant finishedAt,
        Long durationMs) {
}
