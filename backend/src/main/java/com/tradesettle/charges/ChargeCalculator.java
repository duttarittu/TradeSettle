package com.tradesettle.charges;

import java.math.BigDecimal;

public interface ChargeCalculator {

    ChargeType getType();

    BigDecimal calculate(ChargeCalculationContext context);
}
