package com.tradesettle.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;

import com.tradesettle.charges.ChargeCalculationContext;
import com.tradesettle.charges.ChargeCalculator;
import com.tradesettle.charges.ChargeType;
import com.tradesettle.dto.ChargeBreakdown;
import com.tradesettle.dto.ChargesPreviewRequest;
import com.tradesettle.dto.ChargesPreviewResponse;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.repository.InstrumentRepository;

@Service
public class ChargesServiceImpl implements ChargesService {

    private static final int MONEY_SCALE = 2;

    // Spring injects every ChargeCalculator bean here, sorted by each one's
    // @Order. ChargesServiceImpl never names a concrete calculator, so adding a
    // new charge later means adding a new @Component, not touching this class.
    private final List<ChargeCalculator> calculators;
    private final InstrumentRepository instrumentRepository;

    public ChargesServiceImpl(List<ChargeCalculator> calculators, InstrumentRepository instrumentRepository) {
        this.calculators = calculators;
        this.instrumentRepository = instrumentRepository;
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

    @Override
    public ChargesPreviewResponse preview(ChargesPreviewRequest request) {
        Instrument instrument = instrumentRepository.findBySymbol(request.symbol())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Instrument with symbol '" + request.symbol() + "' not found"));

        ChargeBreakdown charges = calculateCharges(request.side(), request.tradeType(), request.quantity(), request.price());
        BigDecimal turnover = request.price().multiply(BigDecimal.valueOf(request.quantity()))
                .setScale(MONEY_SCALE, RoundingMode.HALF_UP);

        // Buying costs you the turnover plus every charge; selling nets you the
        // turnover minus every charge. Only the side that actually applies is set.
        BigDecimal totalCost = null;
        BigDecimal netProceeds = null;
        if (request.side() == Side.BUY) {
            totalCost = turnover.add(charges.totalCharges());
        } else {
            netProceeds = turnover.subtract(charges.totalCharges());
        }

        return new ChargesPreviewResponse(
                instrument.getSymbol(),
                request.side(),
                request.tradeType(),
                request.quantity(),
                request.price(),
                turnover,
                charges,
                totalCost,
                netProceeds);
    }
}
