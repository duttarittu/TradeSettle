package com.tradesettle.dto;

import java.math.BigDecimal;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

// totalCost is set for a BUY preview (turnover + charges: what you pay);
// netProceeds is set for a SELL preview (turnover - charges: what you receive).
// Only one of the two is ever non-null, depending on side.
public record ChargesPreviewResponse(
        String symbol,
        Side side,
        TradeType tradeType,
        Integer quantity,
        BigDecimal price,
        BigDecimal turnover,
        ChargeBreakdown charges,
        BigDecimal totalCost,
        BigDecimal netProceeds) {
}
