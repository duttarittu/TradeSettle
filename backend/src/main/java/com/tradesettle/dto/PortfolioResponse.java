package com.tradesettle.dto;

import java.math.BigDecimal;
import java.util.List;

public record PortfolioResponse(
        List<HoldingResponse> holdings,
        BigDecimal totalInvestedValue,
        BigDecimal totalCurrentValue,
        BigDecimal totalUnrealizedPnl,
        BigDecimal totalUnrealizedPnlPercent) {
}
