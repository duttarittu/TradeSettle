package com.tradesettle.charges;

import java.math.BigDecimal;

import com.tradesettle.config.ChargesProperties;

// Fixed rates shared by every calculator/service test, matching application.yml's
// illustrative values. Kept in one place so a rate change only requires updating
// the expected amounts, not hunting through every test file.
public final class TestCharges {

    private TestCharges() {
    }

    public static ChargesProperties properties() {
        return new ChargesProperties(
                new ChargesProperties.Stt(new BigDecimal("0.001"), new BigDecimal("0.00025")),
                new ChargesProperties.Brokerage(new BigDecimal("0.0003"), new BigDecimal("20.00")),
                new BigDecimal("0.0000345"),
                new BigDecimal("0.000001"),
                new BigDecimal("0.18"),
                new ChargesProperties.StampDuty(new BigDecimal("0.00015"), new BigDecimal("0.00003")));
    }
}
