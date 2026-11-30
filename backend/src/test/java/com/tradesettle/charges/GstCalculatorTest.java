package com.tradesettle.charges;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

class GstCalculatorTest {

    private final GstCalculator calculator = new GstCalculator(TestCharges.properties());

    @Test
    void calculate_onBrokerageExchangeAndSebiFee_roundedHalfUp() {
        // base = 20.00 + 5.18 + 0.15 = 25.33 -> 25.33 * 0.18 = 4.5594 -> 4.56
        ChargeCalculationContext context = contextWith(
                new BigDecimal("20.00"), new BigDecimal("5.18"), new BigDecimal("0.15"));

        assertThat(calculator.calculate(context)).isEqualByComparingTo("4.56");
    }

    @Test
    void calculate_ignoresSttAndStampDuty() {
        // Only brokerage + exchange + SEBI fee form the GST base; STT and stamp duty
        // must be excluded even though they're present in the context.
        ChargeCalculationContext context = contextWith(new BigDecimal("10.00"), BigDecimal.ZERO, BigDecimal.ZERO)
                .withComputed(ChargeType.STT, new BigDecimal("999.99"))
                .withComputed(ChargeType.STAMP_DUTY, new BigDecimal("999.99"));

        assertThat(calculator.calculate(context)).isEqualByComparingTo("1.80");
    }

    @Test
    void calculate_whenBaseIsZero_returnsZero() {
        ChargeCalculationContext context = contextWith(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

        assertThat(calculator.calculate(context)).isEqualByComparingTo("0.00");
    }

    private ChargeCalculationContext contextWith(BigDecimal brokerage, BigDecimal exchangeCharge, BigDecimal sebiFee) {
        return ChargeCalculationContext.initial(Side.BUY, TradeType.DELIVERY, BigDecimal.ZERO)
                .withComputed(ChargeType.BROKERAGE, brokerage)
                .withComputed(ChargeType.EXCHANGE_TRANSACTION, exchangeCharge)
                .withComputed(ChargeType.SEBI_FEE, sebiFee);
    }
}
