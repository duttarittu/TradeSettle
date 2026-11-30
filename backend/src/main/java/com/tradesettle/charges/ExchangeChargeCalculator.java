package com.tradesettle.charges;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.tradesettle.config.ChargesProperties;

@Component
@Order(3)
public class ExchangeChargeCalculator implements ChargeCalculator {

    private final ChargesProperties properties;

    public ExchangeChargeCalculator(ChargesProperties properties) {
        this.properties = properties;
    }

    @Override
    public ChargeType getType() {
        return ChargeType.EXCHANGE_TRANSACTION;
    }

    @Override
    public BigDecimal calculate(ChargeCalculationContext context) {
        return context.turnover().multiply(properties.exchangeTransactionRate()).setScale(2, RoundingMode.HALF_UP);
    }
}
