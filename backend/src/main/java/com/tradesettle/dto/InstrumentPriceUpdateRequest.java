package com.tradesettle.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record InstrumentPriceUpdateRequest(
        @NotNull @Positive BigDecimal lastPrice
) {
}
