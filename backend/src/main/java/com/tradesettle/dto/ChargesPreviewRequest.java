package com.tradesettle.dto;

import java.math.BigDecimal;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ChargesPreviewRequest(
        @NotBlank String symbol,
        @NotNull Side side,
        @NotNull TradeType tradeType,
        @NotNull @Positive Integer quantity,
        @NotNull @Positive BigDecimal price) {
}
