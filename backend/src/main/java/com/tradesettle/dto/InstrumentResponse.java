package com.tradesettle.dto;

import java.math.BigDecimal;

public record InstrumentResponse(
        Long id,
        String symbol,
        String name,
        String isin,
        BigDecimal lastPrice
) {
}
