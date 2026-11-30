package com.tradesettle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tradesettle.dto.HoldingResponse;
import com.tradesettle.dto.PortfolioResponse;
import com.tradesettle.entity.Holding;
import com.tradesettle.entity.Instrument;
import com.tradesettle.repository.HoldingRepository;

@ExtendWith(MockitoExtension.class)
class PortfolioServiceImplTest {

    @Mock
    private HoldingRepository holdingRepository;

    @InjectMocks
    private PortfolioServiceImpl portfolioService;

    @Test
    void getPortfolio_whenHoldingIsInProfit_computesPositivePnl() {
        when(holdingRepository.findByUserId(1L)).thenReturn(List.of(holdingOf("INFY", 10, "100.00", "150.00")));

        PortfolioResponse result = portfolioService.getPortfolio(1L);

        assertThat(result.holdings()).hasSize(1);
        HoldingResponse holding = result.holdings().get(0);
        assertThat(holding.symbol()).isEqualTo("INFY");
        assertThat(holding.investedValue()).isEqualByComparingTo("1000.00");
        assertThat(holding.currentValue()).isEqualByComparingTo("1500.00");
        assertThat(holding.unrealizedPnl()).isEqualByComparingTo("500.00");
        assertThat(holding.unrealizedPnlPercent()).isEqualByComparingTo("50.00");
        assertThat(result.totalInvestedValue()).isEqualByComparingTo("1000.00");
        assertThat(result.totalCurrentValue()).isEqualByComparingTo("1500.00");
        assertThat(result.totalUnrealizedPnl()).isEqualByComparingTo("500.00");
        assertThat(result.totalUnrealizedPnlPercent()).isEqualByComparingTo("50.00");
    }

    @Test
    void getPortfolio_whenHoldingIsAtALoss_computesNegativePnl() {
        when(holdingRepository.findByUserId(1L)).thenReturn(List.of(holdingOf("TCS", 10, "200.00", "150.00")));

        PortfolioResponse result = portfolioService.getPortfolio(1L);

        HoldingResponse holding = result.holdings().get(0);
        assertThat(holding.unrealizedPnl()).isEqualByComparingTo("-500.00");
        assertThat(holding.unrealizedPnlPercent()).isEqualByComparingTo("-25.00");
        assertThat(result.totalUnrealizedPnl()).isEqualByComparingTo("-500.00");
        assertThat(result.totalUnrealizedPnlPercent()).isEqualByComparingTo("-25.00");
    }

    @Test
    void getPortfolio_whenNoHoldings_returnsZeroedTotalsWithoutDividingByZero() {
        when(holdingRepository.findByUserId(1L)).thenReturn(List.of());

        PortfolioResponse result = portfolioService.getPortfolio(1L);

        assertThat(result.holdings()).isEmpty();
        assertThat(result.totalInvestedValue()).isEqualByComparingTo("0.00");
        assertThat(result.totalCurrentValue()).isEqualByComparingTo("0.00");
        assertThat(result.totalUnrealizedPnl()).isEqualByComparingTo("0.00");
        assertThat(result.totalUnrealizedPnlPercent()).isEqualByComparingTo("0.00");
    }

    private Holding holdingOf(String symbol, int quantity, String averageBuyPrice, String lastPrice) {
        Instrument instrument = new Instrument();
        instrument.setSymbol(symbol);
        instrument.setLastPrice(new BigDecimal(lastPrice));

        Holding holding = new Holding();
        holding.setInstrument(instrument);
        holding.setQuantity(quantity);
        holding.setAverageBuyPrice(new BigDecimal(averageBuyPrice));
        return holding;
    }
}
