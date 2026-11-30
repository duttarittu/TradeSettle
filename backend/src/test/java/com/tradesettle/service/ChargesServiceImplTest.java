package com.tradesettle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.tradesettle.charges.BrokerageCalculator;
import com.tradesettle.charges.ExchangeChargeCalculator;
import com.tradesettle.charges.GstCalculator;
import com.tradesettle.charges.SebiFeeCalculator;
import com.tradesettle.charges.StampDutyCalculator;
import com.tradesettle.charges.SttCalculator;
import com.tradesettle.charges.TestCharges;
import com.tradesettle.dto.ChargeBreakdown;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;
import com.tradesettle.repository.InstrumentRepository;

class ChargesServiceImplTest {

    // Mirrors the @Order Spring would apply in production: GST last, so it can
    // read brokerage/exchange/SEBI fee out of the context the earlier calculators
    // populated. These tests only exercise calculateCharges(), which never
    // touches the repository, so it's an unstubbed mock purely to satisfy the
    // constructor; preview() is covered separately in ChargesControllerTest.
    private final ChargesService service = new ChargesServiceImpl(List.of(
            new SttCalculator(TestCharges.properties()),
            new BrokerageCalculator(TestCharges.properties()),
            new ExchangeChargeCalculator(TestCharges.properties()),
            new SebiFeeCalculator(TestCharges.properties()),
            new StampDutyCalculator(TestCharges.properties()),
            new GstCalculator(TestCharges.properties())),
            mock(InstrumentRepository.class));

    @Test
    void calculateCharges_deliveryBuy_capsBrokerageAndChargesStampDuty() {
        ChargeBreakdown result = service.calculateCharges(Side.BUY, TradeType.DELIVERY, 100, new BigDecimal("1500.00"));

        assertBreakdown(result, "150.00", "20.00", "5.18", "0.15", "22.50", "4.56", "202.39");
    }

    @Test
    void calculateCharges_deliverySell_noStampDuty() {
        ChargeBreakdown result = service.calculateCharges(Side.SELL, TradeType.DELIVERY, 100, new BigDecimal("1500.00"));

        assertBreakdown(result, "150.00", "20.00", "5.18", "0.15", "0.00", "4.56", "179.89");
    }

    @Test
    void calculateCharges_intradayBuy_noSttButHasStampDuty() {
        ChargeBreakdown result = service.calculateCharges(Side.BUY, TradeType.INTRADAY, 100, new BigDecimal("1500.00"));

        assertBreakdown(result, "0.00", "20.00", "5.18", "0.15", "4.50", "4.56", "34.39");
    }

    @Test
    void calculateCharges_intradaySell_sttAppliesButNoStampDuty() {
        ChargeBreakdown result = service.calculateCharges(Side.SELL, TradeType.INTRADAY, 100, new BigDecimal("1500.00"));

        assertBreakdown(result, "37.50", "20.00", "5.18", "0.15", "0.00", "4.56", "67.39");
    }

    @Test
    void calculateCharges_smallTurnover_brokerageCapNotApplied() {
        ChargeBreakdown result = service.calculateCharges(Side.BUY, TradeType.DELIVERY, 10, new BigDecimal("100.00"));

        assertBreakdown(result, "1.00", "0.30", "0.03", "0.00", "0.15", "0.06", "1.54");
    }

    @Test
    void calculateCharges_zeroQuantity_everyChargeIsZero() {
        ChargeBreakdown result = service.calculateCharges(Side.BUY, TradeType.DELIVERY, 0, new BigDecimal("1500.00"));

        assertBreakdown(result, "0.00", "0.00", "0.00", "0.00", "0.00", "0.00", "0.00");
    }

    private void assertBreakdown(ChargeBreakdown actual, String stt, String brokerage, String exchange,
                                  String sebiFee, String stampDuty, String gst, String total) {
        assertThat(actual.stt()).isEqualByComparingTo(stt);
        assertThat(actual.brokerage()).isEqualByComparingTo(brokerage);
        assertThat(actual.exchangeTransactionCharge()).isEqualByComparingTo(exchange);
        assertThat(actual.sebiFee()).isEqualByComparingTo(sebiFee);
        assertThat(actual.stampDuty()).isEqualByComparingTo(stampDuty);
        assertThat(actual.gst()).isEqualByComparingTo(gst);
        assertThat(actual.totalCharges()).isEqualByComparingTo(total);
    }
}
