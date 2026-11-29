package com.tradesettle.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record InstrumentCreateRequest(
        @NotBlank @Size(max = 20) String symbol,
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(min = 12, max = 12) String isin,
        @NotNull @Positive BigDecimal lastPrice
) {
}
