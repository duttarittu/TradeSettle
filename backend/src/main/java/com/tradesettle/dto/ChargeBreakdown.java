package com.tradesettle.dto;

import java.math.BigDecimal;

public record ChargeBreakdown(
        BigDecimal stt,
        BigDecimal brokerage,
        BigDecimal exchangeTransactionCharge,
        BigDecimal sebiFee,
        BigDecimal stampDuty,
        BigDecimal gst,
        BigDecimal totalCharges) {
}
