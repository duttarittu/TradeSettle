package com.tradesettle.dto;

import java.math.BigDecimal;

public record HoldingResponse(
        String symbol,
        Integer quantity,
        BigDecimal averageBuyPrice,
        BigDecimal currentPrice,
        BigDecimal investedValue,
        BigDecimal currentValue,
        BigDecimal unrealizedPnl,
        BigDecimal unrealizedPnlPercent) {
}
