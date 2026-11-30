package com.tradesettle.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tradesettle.dto.HoldingResponse;
import com.tradesettle.dto.PortfolioResponse;
import com.tradesettle.entity.Holding;
import com.tradesettle.repository.HoldingRepository;

@Service
public class PortfolioServiceImpl implements PortfolioService {

    private static final int SCALE = 2;

    private final HoldingRepository holdingRepository;

    public PortfolioServiceImpl(HoldingRepository holdingRepository) {
        this.holdingRepository = holdingRepository;
    }

    // readOnly = true keeps the session open long enough to read each holding's
    // lazily-fetched Instrument (open-in-view is disabled), without which
    // mapping to HoldingResponse would throw outside the transaction.
    @Override
    @Transactional(readOnly = true)
    public PortfolioResponse getPortfolio(Long userId) {
        List<HoldingResponse> holdings = holdingRepository.findByUserId(userId).stream()
                .map(this::toHoldingResponse)
                .toList();

        BigDecimal totalInvestedValue = holdings.stream()
                .map(HoldingResponse::investedValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCurrentValue = holdings.stream()
                .map(HoldingResponse::currentValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalUnrealizedPnl = totalCurrentValue.subtract(totalInvestedValue).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal totalUnrealizedPnlPercent = percentOf(totalUnrealizedPnl, totalInvestedValue);

        return new PortfolioResponse(holdings, totalInvestedValue, totalCurrentValue,
                totalUnrealizedPnl, totalUnrealizedPnlPercent);
    }

    private HoldingResponse toHoldingResponse(Holding holding) {
        BigDecimal quantity = BigDecimal.valueOf(holding.getQuantity());
        BigDecimal averageBuyPrice = holding.getAverageBuyPrice();
        BigDecimal currentPrice = holding.getInstrument().getLastPrice();

        BigDecimal investedValue = averageBuyPrice.multiply(quantity).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal currentValue = currentPrice.multiply(quantity).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal unrealizedPnl = currentValue.subtract(investedValue).setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal unrealizedPnlPercent = percentOf(unrealizedPnl, investedValue);

        return new HoldingResponse(
                holding.getInstrument().getSymbol(),
                holding.getQuantity(),
                averageBuyPrice,
                currentPrice,
                investedValue,
                currentValue,
                unrealizedPnl,
                unrealizedPnlPercent);
    }

    // Guards against a zero invested base (an empty portfolio, or in theory a
    // zero-cost holding) so this never throws ArithmeticException on divide-by-zero.
    private BigDecimal percentOf(BigDecimal amount, BigDecimal base) {
        if (base.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
        }
        return amount.multiply(BigDecimal.valueOf(100)).divide(base, SCALE, RoundingMode.HALF_UP);
    }
}
