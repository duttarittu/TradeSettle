package com.tradesettle.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tradesettle.dto.ChargeBreakdown;
import com.tradesettle.entity.ClientObligation;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.SettlementRun;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;
import com.tradesettle.repository.ClientObligationRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.service.ChargesService;

// ChargesService is mocked here so each test controls the exact ChargeBreakdown for
// its trade(s); the charge arithmetic itself is already covered by
// ChargesServiceImplTest and the calculator tests. This test is purely about how
// ClientSettlementProcessor aggregates those breakdowns into one ClientObligation.
@ExtendWith(MockitoExtension.class)
class ClientSettlementProcessorTest {

    private static final Long USER_ID = 1L;

    @Mock
    private ChargesService chargesService;
    @Mock
    private ClientObligationRepository clientObligationRepository;
    @Mock
    private TradeRepository tradeRepository;

    private ClientSettlementProcessor processor;

    private SettlementRun settlementRun;
    private User user;
    private Instrument instrument;

    @BeforeEach
    void setUp() {
        processor = new ClientSettlementProcessor(chargesService, clientObligationRepository, tradeRepository);

        settlementRun = new SettlementRun();
        settlementRun.setId(9L);

        user = new User();
        user.setId(USER_ID);

        instrument = new Instrument();
        instrument.setId(10L);
        instrument.setSymbol("TSYM1");

        when(clientObligationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void settleClient_buyOnly_netAmountIsNegativeOfCostPlusCharges() {
        Trade buyTrade = tradeOf(1L, Side.BUY, 100, "1500.00");
        when(chargesService.calculateCharges(Side.BUY, TradeType.DELIVERY, 100, new BigDecimal("1500.00")))
                .thenReturn(breakdown("150.00", "20.00", "5.18", "0.15", "22.50", "4.56", "202.39"));

        ClientObligation obligation = processor.settleClient(settlementRun, USER_ID, List.of(buyTrade));

        assertThat(obligation.getTotalBuyValue()).isEqualByComparingTo("150000.00");
        assertThat(obligation.getTotalSellValue()).isEqualByComparingTo("0.00");
        assertThat(obligation.getTotalCharges()).isEqualByComparingTo("202.39");
        // net = sell - buy - charges = 0 - 150000.00 - 202.39
        assertThat(obligation.getNetAmount()).isEqualByComparingTo("-150202.39");
        assertThat(buyTrade.getStatus()).isEqualTo(TradeStatus.SETTLED);
    }

    @Test
    void settleClient_sellOnly_netAmountIsProceedsMinusCharges() {
        Trade sellTrade = tradeOf(2L, Side.SELL, 100, "1500.00");
        when(chargesService.calculateCharges(Side.SELL, TradeType.DELIVERY, 100, new BigDecimal("1500.00")))
                .thenReturn(breakdown("150.00", "20.00", "5.18", "0.15", "0.00", "4.56", "179.89"));

        ClientObligation obligation = processor.settleClient(settlementRun, USER_ID, List.of(sellTrade));

        assertThat(obligation.getTotalBuyValue()).isEqualByComparingTo("0.00");
        assertThat(obligation.getTotalSellValue()).isEqualByComparingTo("150000.00");
        assertThat(obligation.getTotalCharges()).isEqualByComparingTo("179.89");
        // net = sell - buy - charges = 150000.00 - 0 - 179.89
        assertThat(obligation.getNetAmount()).isEqualByComparingTo("149820.11");
        assertThat(sellTrade.getStatus()).isEqualTo(TradeStatus.SETTLED);
    }

    @Test
    void settleClient_mixedBuyAndSell_sumsValuesAndChargesAcrossTrades() {
        Trade buyTrade = tradeOf(3L, Side.BUY, 10, "100.00");
        Trade sellTrade = tradeOf(4L, Side.SELL, 5, "200.00");
        when(chargesService.calculateCharges(Side.BUY, TradeType.DELIVERY, 10, new BigDecimal("100.00")))
                .thenReturn(breakdown("1.00", "0.30", "0.03", "0.00", "0.15", "0.06", "1.54"));
        when(chargesService.calculateCharges(Side.SELL, TradeType.DELIVERY, 5, new BigDecimal("200.00")))
                .thenReturn(breakdown("0.25", "0.30", "0.03", "0.00", "0.00", "0.06", "0.64"));

        ClientObligation obligation = processor.settleClient(settlementRun, USER_ID, List.of(buyTrade, sellTrade));

        // buyValue = 10*100.00 = 1000.00, sellValue = 5*200.00 = 1000.00
        assertThat(obligation.getTotalBuyValue()).isEqualByComparingTo("1000.00");
        assertThat(obligation.getTotalSellValue()).isEqualByComparingTo("1000.00");
        assertThat(obligation.getStt()).isEqualByComparingTo("1.25");
        assertThat(obligation.getBrokerage()).isEqualByComparingTo("0.60");
        assertThat(obligation.getExchangeCharges()).isEqualByComparingTo("0.06");
        assertThat(obligation.getSebiFee()).isEqualByComparingTo("0.00");
        assertThat(obligation.getStampDuty()).isEqualByComparingTo("0.15");
        assertThat(obligation.getGst()).isEqualByComparingTo("0.12");
        assertThat(obligation.getTotalCharges()).isEqualByComparingTo("2.18");
        // net = sell - buy - charges = 1000.00 - 1000.00 - 2.18
        assertThat(obligation.getNetAmount()).isEqualByComparingTo("-2.18");
        assertThat(buyTrade.getStatus()).isEqualTo(TradeStatus.SETTLED);
        assertThat(sellTrade.getStatus()).isEqualTo(TradeStatus.SETTLED);
    }

    @Test
    void settleClient_savesObligationLinkedToTheGivenRunAndUser() {
        Trade buyTrade = tradeOf(5L, Side.BUY, 1, "10.00");
        when(chargesService.calculateCharges(any(), any(), any(Integer.class), any()))
                .thenReturn(breakdown("0.00", "0.00", "0.00", "0.00", "0.00", "0.00", "0.00"));

        processor.settleClient(settlementRun, USER_ID, List.of(buyTrade));

        ArgumentCaptor<ClientObligation> captor = ArgumentCaptor.forClass(ClientObligation.class);
        verify(clientObligationRepository).save(captor.capture());
        assertThat(captor.getValue().getSettlementRun()).isSameAs(settlementRun);
        assertThat(captor.getValue().getUser()).isSameAs(user);
        verify(tradeRepository).saveAll(eq(List.of(buyTrade)));
    }

    private Trade tradeOf(Long id, Side side, int quantity, String price) {
        Trade trade = new Trade();
        trade.setId(id);
        trade.setUser(user);
        trade.setInstrument(instrument);
        trade.setSide(side);
        trade.setQuantity(quantity);
        trade.setPrice(new BigDecimal(price));
        trade.setTradeType(TradeType.DELIVERY);
        trade.setStatus(TradeStatus.PENDING);
        return trade;
    }

    private ChargeBreakdown breakdown(String stt, String brokerage, String exchange, String sebiFee,
                                       String stampDuty, String gst, String total) {
        return new ChargeBreakdown(
                new BigDecimal(stt), new BigDecimal(brokerage), new BigDecimal(exchange),
                new BigDecimal(sebiFee), new BigDecimal(stampDuty), new BigDecimal(gst), new BigDecimal(total));
    }
}
