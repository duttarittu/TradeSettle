package com.tradesettle.charges;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

class ExchangeChargeCalculatorTest {

    private final ExchangeChargeCalculator calculator = new ExchangeChargeCalculator(TestCharges.properties());

    @ParameterizedTest(name = "turnover={2} -> exchangeCharge={3}")
    @CsvSource({
            // 150000.00 * 0.0000345 = 5.175 exactly -> a HALF_UP tie, rounds up to 5.18.
            "DELIVERY, BUY, 150000.00, 5.18",
            // 1000.00 * 0.0000345 = 0.0345 -> rounds down to 0.03.
            "DELIVERY, BUY, 1000.00,   0.03",
            "DELIVERY, BUY, 0.00,      0.00",
    })
    void calculate_percentOfTurnoverRoundedHalfUp(TradeType tradeType, Side side, String turnover, String expected) {
        ChargeCalculationContext context = ChargeCalculationContext.initial(side, tradeType, new BigDecimal(turnover));

        BigDecimal result = calculator.calculate(context);

        assertThat(result).isEqualByComparingTo(expected);
    }
}
