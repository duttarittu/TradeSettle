package com.tradesettle.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;

import com.tradesettle.charges.ChargeCalculationContext;
import com.tradesettle.charges.ChargeCalculator;
import com.tradesettle.charges.ChargeType;
import com.tradesettle.dto.ChargeBreakdown;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

@Service
public class ChargesServiceImpl implements ChargesService {

    // Spring injects every ChargeCalculator bean here, sorted by each one's
    // @Order. ChargesServiceImpl never names a concrete calculator, so adding a
    // new charge later means adding a new @Component, not touching this class.
    private final List<ChargeCalculator> calculators;

    public ChargesServiceImpl(List<ChargeCalculator> calculators) {
        this.calculators = calculators;
    }

    @Override
    public ChargeBreakdown calculateCharges(Side side, TradeType tradeType, int quantity, BigDecimal price) {
        BigDecimal turnover = price.multiply(BigDecimal.valueOf(quantity));
        ChargeCalculationContext context = ChargeCalculationContext.initial(side, tradeType, turnover);

        for (ChargeCalculator calculator : calculators) {
            BigDecimal amount = calculator.calculate(context);
            context = context.withComputed(calculator.getType(), amount);
        }

        BigDecimal total = context.computedCharges().values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        return new ChargeBreakdown(
                context.computed(ChargeType.STT),
                context.computed(ChargeType.BROKERAGE),
                context.computed(ChargeType.EXCHANGE_TRANSACTION),
                context.computed(ChargeType.SEBI_FEE),
                context.computed(ChargeType.STAMP_DUTY),
                context.computed(ChargeType.GST),
                total);
    }
}
