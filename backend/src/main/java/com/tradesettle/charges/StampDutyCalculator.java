package com.tradesettle.charges;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.tradesettle.config.ChargesProperties;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

// Stamp duty is a state levy on the buyer only; a sell leg never attracts it.
@Component
@Order(5)
public class StampDutyCalculator implements ChargeCalculator {

    private final ChargesProperties properties;

    public StampDutyCalculator(ChargesProperties properties) {
        this.properties = properties;
    }

    @Override
    public ChargeType getType() {
        return ChargeType.STAMP_DUTY;
    }

    @Override
    public BigDecimal calculate(ChargeCalculationContext context) {
        if (context.side() != Side.BUY) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal rate = context.tradeType() == TradeType.DELIVERY
                ? properties.stampDuty().deliveryBuyRate()
                : properties.stampDuty().intradayBuyRate();
        return context.turnover().multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
