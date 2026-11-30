package com.tradesettle.charges;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.tradesettle.config.ChargesProperties;

// Brokerage is whichever is lower: a percentage of turnover, or a flat cap per
// order. On small trades the percentage wins; on large ones the cap kicks in.
@Component
@Order(2)
public class BrokerageCalculator implements ChargeCalculator {

    private final ChargesProperties properties;

    public BrokerageCalculator(ChargesProperties properties) {
        this.properties = properties;
    }

    @Override
    public ChargeType getType() {
        return ChargeType.BROKERAGE;
    }

    @Override
    public BigDecimal calculate(ChargeCalculationContext context) {
        BigDecimal percentageAmount = context.turnover().multiply(properties.brokerage().percentOfTurnover());
        BigDecimal capped = percentageAmount.min(properties.brokerage().maxPerOrder());
        return capped.setScale(2, RoundingMode.HALF_UP);
    }
}
