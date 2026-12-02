package com.tradesettle.dto;

import java.time.Instant;
import java.time.LocalDate;

public record ContractNoteResponse(
        Long id,
        Long settlementRunId,
        LocalDate settlementDate,
        String content,
        Instant createdAt) {
}
