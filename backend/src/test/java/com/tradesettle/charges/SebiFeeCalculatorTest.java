package com.tradesettle.charges;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

class SebiFeeCalculatorTest {

    private final SebiFeeCalculator calculator = new SebiFeeCalculator(TestCharges.properties());

    @ParameterizedTest(name = "turnover={2} -> sebiFee={3}")
    @CsvSource({
            "DELIVERY, BUY, 150000.00, 0.15",
            // 1000.00 * 0.000001 = 0.001 -> rounds all the way down to 0.00.
            "DELIVERY, BUY, 1000.00,   0.00",
            "DELIVERY, BUY, 0.00,      0.00",
    })
    void calculate_percentOfTurnoverRoundedHalfUp(TradeType tradeType, Side side, String turnover, String expected) {
        ChargeCalculationContext context = ChargeCalculationContext.initial(side, tradeType, new BigDecimal(turnover));

        BigDecimal result = calculator.calculate(context);

        assertThat(result).isEqualByComparingTo(expected);
    }
}
