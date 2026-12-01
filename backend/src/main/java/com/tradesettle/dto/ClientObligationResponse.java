package com.tradesettle.dto;

import java.math.BigDecimal;

public record ClientObligationResponse(
        Long id,
        Long settlementRunId,
        Long userId,
        BigDecimal totalBuyValue,
        BigDecimal totalSellValue,
        BigDecimal stt,
        BigDecimal brokerage,
        BigDecimal exchangeCharges,
        BigDecimal sebiFee,
        BigDecimal gst,
        BigDecimal stampDuty,
        BigDecimal totalCharges,
        // Positive = client receives (net seller); negative = client pays (net buyer).
        BigDecimal netAmount) {
}
