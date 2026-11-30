package com.tradesettle.charges;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.tradesettle.config.ChargesProperties;

// GST applies on brokerage + exchange transaction charge + SEBI fee, so this must
// run after those three. @Order(6) is the highest value among the calculators,
// which puts it last in the Spring-injected List<ChargeCalculator> and lets it
// read their results straight out of the context instead of recomputing them.
@Component
@Order(6)
public class GstCalculator implements ChargeCalculator {

    private final ChargesProperties properties;

    public GstCalculator(ChargesProperties properties) {
        this.properties = properties;
    }

    @Override
    public ChargeType getType() {
        return ChargeType.GST;
    }

    @Override
    public BigDecimal calculate(ChargeCalculationContext context) {
        BigDecimal base = context.computed(ChargeType.BROKERAGE)
                .add(context.computed(ChargeType.EXCHANGE_TRANSACTION))
                .add(context.computed(ChargeType.SEBI_FEE));
        return base.multiply(properties.gstRate()).setScale(2, RoundingMode.HALF_UP);
    }
}
