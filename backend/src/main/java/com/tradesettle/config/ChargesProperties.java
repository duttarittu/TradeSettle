package com.tradesettle.config;

import java.math.BigDecimal;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Values are illustrative, not real NSE/SEBI rates. Binding them here instead of
// @Value on individual fields means every rate for a settlement run is validated
// and available as one typed, immutable object instead of scattered strings.
@ConfigurationProperties(prefix = "tradesettle.charges")
public record ChargesProperties(
        Stt stt,
        Brokerage brokerage,
        BigDecimal exchangeTransactionRate,
        BigDecimal sebiFeeRate,
        BigDecimal gstRate,
        StampDuty stampDuty) {

    public record Stt(BigDecimal deliveryRate, BigDecimal intradaySellRate) {
    }

    public record Brokerage(BigDecimal percentOfTurnover, BigDecimal maxPerOrder) {
    }

    public record StampDuty(BigDecimal deliveryBuyRate, BigDecimal intradayBuyRate) {
    }
}
