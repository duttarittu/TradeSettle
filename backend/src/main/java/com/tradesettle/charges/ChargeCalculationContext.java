package com.tradesettle.charges;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

// Immutable: ChargesServiceImpl folds each calculator's result into a fresh context
// before calling the next calculator, so GstCalculator (which runs last, see its
// @Order) can read brokerage/exchange/SEBI fee out of computedCharges without the
// service having to know GST depends on them.
public record ChargeCalculationContext(
        Side side,
        TradeType tradeType,
        BigDecimal turnover,
        Map<ChargeType, BigDecimal> computedCharges) {

    public static ChargeCalculationContext initial(Side side, TradeType tradeType, BigDecimal turnover) {
        return new ChargeCalculationContext(side, tradeType, turnover, Map.of());
    }

    public BigDecimal computed(ChargeType type) {
        return computedCharges.getOrDefault(type, BigDecimal.ZERO);
    }

    public ChargeCalculationContext withComputed(ChargeType type, BigDecimal amount) {
        Map<ChargeType, BigDecimal> updated = new EnumMap<>(ChargeType.class);
        updated.putAll(computedCharges);
        updated.put(type, amount);
        return new ChargeCalculationContext(side, tradeType, turnover, Map.copyOf(updated));
    }
}
