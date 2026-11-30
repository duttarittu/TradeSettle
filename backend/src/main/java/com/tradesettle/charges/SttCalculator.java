package com.tradesettle.charges;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.tradesettle.config.ChargesProperties;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

// STT applies on both legs for delivery, but only on the sell leg for intraday:
// an intraday buy is squared off the same day and never attracts STT on that leg.
@Component
@Order(1)
public class SttCalculator implements ChargeCalculator {

    private final ChargesProperties properties;

    public SttCalculator(ChargesProperties properties) {
        this.properties = properties;
    }

    @Override
    public ChargeType getType() {
        return ChargeType.STT;
    }

    @Override
    public BigDecimal calculate(ChargeCalculationContext context) {
        if (context.tradeType() == TradeType.INTRADAY && context.side() != Side.SELL) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal rate = context.tradeType() == TradeType.DELIVERY
                ? properties.stt().deliveryRate()
                : properties.stt().intradaySellRate();
        return context.turnover().multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }
}
