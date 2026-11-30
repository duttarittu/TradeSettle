package com.tradesettle.charges;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

class BrokerageCalculatorTest {

    private final BrokerageCalculator calculator = new BrokerageCalculator(TestCharges.properties());

    @ParameterizedTest(name = "turnover={2} -> brokerage={3}")
    @CsvSource({
            // Large turnover: 0.03% of it exceeds the 20.00 cap, so the cap wins.
            "DELIVERY, BUY,  150000.00, 20.00",
            // Side/trade type never affect brokerage.
            "INTRADAY, SELL, 150000.00, 20.00",
            // Small turnover: 0.03% of it is below the cap, so the percentage wins.
            "DELIVERY, BUY,  1000.00,   0.30",
            "DELIVERY, BUY,  0.00,      0.00",
    })
    void calculate_lowerOfPercentageOrCap(TradeType tradeType, Side side, String turnover, String expected) {
        ChargeCalculationContext context = ChargeCalculationContext.initial(side, tradeType, new BigDecimal(turnover));

        BigDecimal result = calculator.calculate(context);

        assertThat(result).isEqualByComparingTo(expected);
    }
}
