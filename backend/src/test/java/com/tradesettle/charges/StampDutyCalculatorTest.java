package com.tradesettle.charges;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

class StampDutyCalculatorTest {

    private final StampDutyCalculator calculator = new StampDutyCalculator(TestCharges.properties());

    @ParameterizedTest(name = "{0} {1} turnover={2} -> stampDuty={3}")
    @CsvSource({
            "DELIVERY, BUY,  150000.00, 22.50",
            "INTRADAY, BUY,  150000.00, 4.50",
            // Sell leg never attracts stamp duty, regardless of trade type.
            "DELIVERY, SELL, 150000.00, 0.00",
            "INTRADAY, SELL, 150000.00, 0.00",
            "DELIVERY, BUY,  0.00,      0.00",
    })
    void calculate_buyOnlyByTradeType(TradeType tradeType, Side side, String turnover, String expected) {
        ChargeCalculationContext context = ChargeCalculationContext.initial(side, tradeType, new BigDecimal(turnover));

        BigDecimal result = calculator.calculate(context);

        assertThat(result).isEqualByComparingTo(expected);
    }
}
