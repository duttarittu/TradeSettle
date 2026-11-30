package com.tradesettle.charges;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.tradesettle.config.ChargesProperties;

@Component
@Order(4)
public class SebiFeeCalculator implements ChargeCalculator {

    private final ChargesProperties properties;

    public SebiFeeCalculator(ChargesProperties properties) {
        this.properties = properties;
    }

    @Override
    public ChargeType getType() {
        return ChargeType.SEBI_FEE;
    }

    @Override
    public BigDecimal calculate(ChargeCalculationContext context) {
        return context.turnover().multiply(properties.sebiFeeRate()).setScale(2, RoundingMode.HALF_UP);
    }
}
