package com.tradesettle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import com.tradesettle.dto.TradeRequest;
import com.tradesettle.dto.TradeResponse;
import com.tradesettle.entity.Holding;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;
import com.tradesettle.exception.InsufficientHoldingException;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.mapper.TradeMapper;
import com.tradesettle.repository.HoldingRepository;
import com.tradesettle.repository.InstrumentRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.repository.UserRepository;

// TradeMapper has no dependencies of its own, so a real instance is used here rather
// than a mock, for the same reason as InstrumentServiceImplTest: it keeps assertions
// honest about actual mapping instead of a stub's canned value.
@ExtendWith(MockitoExtension.class)
class TradeServiceImplTest {

    private static final Long USER_ID = 1L;

    @Mock
    private TradeRepository tradeRepository;
    @Mock
    private HoldingRepository holdingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private InstrumentRepository instrumentRepository;

    private final TradeMapper tradeMapper = new TradeMapper();

    private TradeServiceImpl tradeService;

    private User user;
    private Instrument instrument;

    @BeforeEach
    void setUp() {
        tradeService = new TradeServiceImpl(tradeRepository, holdingRepository, userRepository, instrumentRepository, tradeMapper);

        user = new User();
        user.setId(USER_ID);
        user.setName("Rittu Dutta");
        user.setEmail("rittu@example.com");

        instrument = new Instrument();
        instrument.setId(10L);
        instrument.setSymbol("INFY");
        instrument.setName("Infosys Ltd");
        instrument.setIsin("INE009A01021");
        instrument.setLastPrice(new BigDecimal("1850.00"));
    }

    private void stubUserFound() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
    }

    private void stubInstrumentFound() {
        when(instrumentRepository.findBySymbol("INFY")).thenReturn(Optional.of(instrument));
    }

    private void stubTradeSaveAssignsId() {
        when(tradeRepository.save(any(Trade.class))).thenAnswer(invocation -> {
            Trade saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });
    }

    private Holding existingHolding(int quantity, BigDecimal averageBuyPrice) {
        Holding holding = new Holding();
        holding.setUser(user);
        holding.setInstrument(instrument);
        holding.setQuantity(quantity);
        holding.setAverageBuyPrice(averageBuyPrice);
        return holding;
    }

    @Test
    void placeTrade_whenUserNotFound_throwsResourceNotFoundException() {
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());
        TradeRequest request = new TradeRequest("INFY", Side.BUY, 1, new BigDecimal("100.00"), TradeType.DELIVERY);

        assertThatThrownBy(() -> tradeService.placeTrade(USER_ID, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void placeTrade_whenInstrumentNotFound_throwsResourceNotFoundException() {
        stubUserFound();
        when(instrumentRepository.findBySymbol("XXXX")).thenReturn(Optional.empty());
        TradeRequest request = new TradeRequest("XXXX", Side.BUY, 1, new BigDecimal("100.00"), TradeType.DELIVERY);

        assertThatThrownBy(() -> tradeService.placeTrade(USER_ID, request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void placeTrade_buyDeliveryWithNoExistingHolding_createsHoldingAtTradePrice() {
        stubUserFound();
        stubInstrumentFound();
        stubTradeSaveAssignsId();
        when(holdingRepository.findByUserIdAndInstrumentIdForUpdate(USER_ID, instrument.getId())).thenReturn(Optional.empty());
        TradeRequest request = new TradeRequest("INFY", Side.BUY, 10, new BigDecimal("1850.00"), TradeType.DELIVERY);

        tradeService.placeTrade(USER_ID, request);

        ArgumentCaptor<Holding> captor = ArgumentCaptor.forClass(Holding.class);
        verify(holdingRepository).save(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(10);
        assertThat(captor.getValue().getAverageBuyPrice()).isEqualTo(new BigDecimal("1850.00"));
    }

    @Test
    void placeTrade_buyDeliveryWithExistingHolding_computesWeightedAveragePriceWithHalfUpRounding() {
        // existing: 3 @ 100.00 (cost 300.00); buy: 3 @ 100.01 (cost 300.03)
        // (300.00 + 300.03) / 6 = 100.005 -> HALF_UP rounds to 100.01
        stubUserFound();
        stubInstrumentFound();
        stubTradeSaveAssignsId();
        Holding existing = existingHolding(3, new BigDecimal("100.00"));
        when(holdingRepository.findByUserIdAndInstrumentIdForUpdate(USER_ID, instrument.getId())).thenReturn(Optional.of(existing));
        TradeRequest request = new TradeRequest("INFY", Side.BUY, 3, new BigDecimal("100.01"), TradeType.DELIVERY);

        tradeService.placeTrade(USER_ID, request);

        ArgumentCaptor<Holding> captor = ArgumentCaptor.forClass(Holding.class);
        verify(holdingRepository).save(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(6);
        assertThat(captor.getValue().getAverageBuyPrice()).isEqualTo(new BigDecimal("100.01"));
    }

    @Test
    void placeTrade_sellDeliveryMoreThanHeld_throwsInsufficientHoldingExceptionAndSavesNoTrade() {
        stubUserFound();
        stubInstrumentFound();
        Holding existing = existingHolding(5, new BigDecimal("1800.00"));
        when(holdingRepository.findByUserIdAndInstrumentIdForUpdate(USER_ID, instrument.getId())).thenReturn(Optional.of(existing));
        TradeRequest request = new TradeRequest("INFY", Side.SELL, 10, new BigDecimal("1850.00"), TradeType.DELIVERY);

        assertThatThrownBy(() -> tradeService.placeTrade(USER_ID, request))
                .isInstanceOf(InsufficientHoldingException.class)
                .hasMessageContaining("only 5 held");

        verify(tradeRepository, never()).save(any());
    }

    @Test
    void placeTrade_sellDeliveryMoreThanHeldWithNoHoldingAtAll_throwsInsufficientHoldingException() {
        stubUserFound();
        stubInstrumentFound();
        when(holdingRepository.findByUserIdAndInstrumentIdForUpdate(USER_ID, instrument.getId())).thenReturn(Optional.empty());
        TradeRequest request = new TradeRequest("INFY", Side.SELL, 1, new BigDecimal("1850.00"), TradeType.DELIVERY);

        assertThatThrownBy(() -> tradeService.placeTrade(USER_ID, request))
                .isInstanceOf(InsufficientHoldingException.class)
                .hasMessageContaining("only 0 held");
    }

    @Test
    void placeTrade_sellDeliveryExactHeldQuantity_deletesHolding() {
        stubUserFound();
        stubInstrumentFound();
        stubTradeSaveAssignsId();
        Holding existing = existingHolding(5, new BigDecimal("1800.00"));
        when(holdingRepository.findByUserIdAndInstrumentIdForUpdate(USER_ID, instrument.getId())).thenReturn(Optional.of(existing));
        TradeRequest request = new TradeRequest("INFY", Side.SELL, 5, new BigDecimal("1900.00"), TradeType.DELIVERY);

        tradeService.placeTrade(USER_ID, request);

        verify(holdingRepository).delete(existing);
        verify(holdingRepository, never()).save(any());
    }

    @Test
    void placeTrade_sellDeliveryPartialQuantity_reducesQuantityButKeepsAveragePrice() {
        stubUserFound();
        stubInstrumentFound();
        stubTradeSaveAssignsId();
        Holding existing = existingHolding(5, new BigDecimal("1800.00"));
        when(holdingRepository.findByUserIdAndInstrumentIdForUpdate(USER_ID, instrument.getId())).thenReturn(Optional.of(existing));
        TradeRequest request = new TradeRequest("INFY", Side.SELL, 2, new BigDecimal("1900.00"), TradeType.DELIVERY);

        tradeService.placeTrade(USER_ID, request);

        ArgumentCaptor<Holding> captor = ArgumentCaptor.forClass(Holding.class);
        verify(holdingRepository).save(captor.capture());
        assertThat(captor.getValue().getQuantity()).isEqualTo(3);
        assertThat(captor.getValue().getAverageBuyPrice()).isEqualTo(new BigDecimal("1800.00"));
    }

    @Test
    void placeTrade_intradayTrade_neverTouchesHoldingEvenWhenSellingMoreThanAnyPlausibleHolding() {
        stubUserFound();
        stubInstrumentFound();
        stubTradeSaveAssignsId();
        TradeRequest request = new TradeRequest("INFY", Side.SELL, 1_000_000, new BigDecimal("1850.00"), TradeType.INTRADAY);

        TradeResponse response = tradeService.placeTrade(USER_ID, request);

        assertThat(response.tradeType()).isEqualTo(TradeType.INTRADAY);
        verifyNoInteractions(holdingRepository);
    }

    @Test
    void getTradeById_whenFound_returnsMappedTrade() {
        Trade trade = new Trade();
        trade.setId(100L);
        trade.setUser(user);
        trade.setInstrument(instrument);
        trade.setSide(Side.BUY);
        trade.setQuantity(10);
        trade.setPrice(new BigDecimal("1850.00"));
        trade.setTradeType(TradeType.DELIVERY);
        trade.setStatus(TradeStatus.PENDING);
        when(tradeRepository.findByIdAndUser_Id(100L, USER_ID)).thenReturn(Optional.of(trade));

        TradeResponse response = tradeService.getTradeById(USER_ID, 100L);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.symbol()).isEqualTo("INFY");
    }

    @Test
    void getTradeById_whenNotFound_throwsResourceNotFoundException() {
        when(tradeRepository.findByIdAndUser_Id(999L, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tradeService.getTradeById(USER_ID, 999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    void listTrades_returnsMappedPage() {
        Trade trade = new Trade();
        trade.setId(100L);
        trade.setUser(user);
        trade.setInstrument(instrument);
        trade.setSide(Side.BUY);
        trade.setQuantity(10);
        trade.setPrice(new BigDecimal("1850.00"));
        trade.setTradeType(TradeType.DELIVERY);
        trade.setStatus(TradeStatus.PENDING);
        Pageable pageable = PageRequest.of(0, 10);
        Page<Trade> page = new PageImpl<>(List.of(trade), pageable, 1);
        when(tradeRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);

        Page<TradeResponse> result = tradeService.listTrades(USER_ID, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).symbol()).isEqualTo("INFY");
    }
}
