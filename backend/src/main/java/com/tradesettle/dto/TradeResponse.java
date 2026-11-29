package com.tradesettle.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;

public record TradeResponse(
        Long id,
        Long userId,
        String symbol,
        Side side,
        Integer quantity,
        BigDecimal price,
        TradeType tradeType,
        LocalDate tradeDate,
        TradeStatus status
) {
}
