package com.tradesettle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.SettlementMode;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;
import com.tradesettle.exception.SettlementAlreadyRunException;
import com.tradesettle.mapper.SettlementMapper;
import com.tradesettle.repository.ClientObligationRepository;
import com.tradesettle.repository.SettlementRunRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.settlement.ClientSettlementProcessor;

// ClientSettlementProcessor is mocked here deliberately: these tests are about the
// orchestrator's job (grouping, dispatching, counting, idempotency), not about
// charge arithmetic - that's ClientSettlementProcessorTest's job.
@ExtendWith(MockitoExtension.class)
class SettlementServiceImplTest {

    private static final LocalDate DATE = LocalDate.of(2026, 3, 1);

    @Mock
    private TradeRepository tradeRepository;
    @Mock
    private SettlementRunRepository settlementRunRepository;
    @Mock
    private ClientObligationRepository clientObligationRepository;
    @Mock
    private ClientSettlementProcessor clientSettlementProcessor;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private final SettlementMapper settlementMapper = new SettlementMapper();

    // A real small pool, not a mock: these tests need CompletableFuture.supplyAsync
    // to actually hop threads for the parallel-mode assertions to mean anything.
    private ExecutorService executor;
    private SettlementServiceImpl settlementService;

    private User user1;
    private User user2;

    @BeforeEach
    void setUp() {
        executor = Executors.newFixedThreadPool(4);
        settlementService = new SettlementServiceImpl(
                tradeRepository, settlementRunRepository, clientObligationRepository,
                clientSettlementProcessor, executor, settlementMapper, eventPublisher);

        user1 = new User();
        user1.setId(1L);
        user2 = new User();
        user2.setId(2L);

        // startRun()/finishRun() each do one save(); echoing the argument back
        // keeps the same SettlementRun instance flowing through the orchestrator,
        // same as a real save() would for an entity that already has an id after
        // the first call.
        lenient().when(settlementRunRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
    }

    @Test
    void runSettlement_groupsTradesByUser_andSettlesEachClientSeparately() {
        Trade user1TradeA = tradeOf(100L, user1);
        Trade user1TradeB = tradeOf(101L, user1);
        Trade user2TradeA = tradeOf(200L, user2);
        when(tradeRepository.findByStatusAndTradeDateFetchingUserAndInstrument(TradeStatus.PENDING, DATE))
                .thenReturn(List.of(user1TradeA, user1TradeB, user2TradeA));

        settlementService.runSettlement(DATE, SettlementMode.SEQUENTIAL);

        ArgumentCaptor<Long> userIdCaptor = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<List<Trade>> tradesCaptor = ArgumentCaptor.forClass(List.class);
        verify(clientSettlementProcessor, times(2))
                .settleClient(any(), userIdCaptor.capture(), tradesCaptor.capture());

        Map<Long, Integer> groupSizeByUserId = new HashMap<>();
        for (int i = 0; i < userIdCaptor.getAllValues().size(); i++) {
            groupSizeByUserId.put(userIdCaptor.getAllValues().get(i), tradesCaptor.getAllValues().get(i).size());
        }
        assertThat(groupSizeByUserId).containsEntry(1L, 2).containsEntry(2L, 1);
    }

    @Test
    void runSettlement_whenOneClientFails_othersStillSettle() {
        Trade user1TradeA = tradeOf(100L, user1);
        Trade user1TradeB = tradeOf(101L, user1);
        Trade user2TradeA = tradeOf(200L, user2);
        when(tradeRepository.findByStatusAndTradeDateFetchingUserAndInstrument(TradeStatus.PENDING, DATE))
                .thenReturn(List.of(user1TradeA, user1TradeB, user2TradeA));
        // lenient(): PARALLEL mode calls this mock from two different executor
        // threads at once (one per client); Mockito's strict-stub argument
        // matching isn't safe against that and can throw a spurious
        // PotentialStubbingProblem instead of the mismatch simply not applying.
        lenient().doThrow(new RuntimeException("boom")).when(clientSettlementProcessor)
                .settleClient(any(), eq(1L), anyList());

        SettlementRunResponse result = settlementService.runSettlement(DATE, SettlementMode.PARALLEL);

        verify(clientSettlementProcessor).markTradesFailed(eq(1L), eq(List.of(100L, 101L)), any());
        verify(clientSettlementProcessor, never()).markTradesFailed(eq(2L), any(), any());
        assertThat(result.totalTrades()).isEqualTo(3);
        assertThat(result.settledTrades()).isEqualTo(1);
        assertThat(result.failedTrades()).isEqualTo(2);
    }

    @Test
    void runSettlement_whenDateAlreadyHasARun_rejectsWithoutLoadingTrades() {
        when(settlementRunRepository.save(any()))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));

        assertThatThrownBy(() -> settlementService.runSettlement(DATE, SettlementMode.PARALLEL))
                .isInstanceOf(SettlementAlreadyRunException.class)
                .hasMessageContaining(DATE.toString());

        verify(tradeRepository, never()).findByStatusAndTradeDateFetchingUserAndInstrument(any(), any());
    }

    @Test
    void runSettlement_sequentialAndParallel_produceTheSameCounts() {
        Trade user1TradeA = tradeOf(100L, user1);
        Trade user1TradeB = tradeOf(101L, user1);
        Trade user2TradeA = tradeOf(200L, user2);
        when(tradeRepository.findByStatusAndTradeDateFetchingUserAndInstrument(TradeStatus.PENDING, DATE))
                .thenReturn(List.of(user1TradeA, user1TradeB, user2TradeA));
        // lenient(): see runSettlement_whenOneClientFails_othersStillSettle for why.
        lenient().doThrow(new RuntimeException("boom")).when(clientSettlementProcessor)
                .settleClient(any(), eq(1L), anyList());

        SettlementRunResponse sequential = settlementService.runSettlement(DATE, SettlementMode.SEQUENTIAL);
        SettlementRunResponse parallel = settlementService.runSettlement(DATE, SettlementMode.PARALLEL);

        assertThat(parallel.totalTrades()).isEqualTo(sequential.totalTrades());
        assertThat(parallel.settledTrades()).isEqualTo(sequential.settledTrades());
        assertThat(parallel.failedTrades()).isEqualTo(sequential.failedTrades());
    }

    private Trade tradeOf(Long id, User user) {
        Trade trade = new Trade();
        trade.setId(id);
        trade.setUser(user);
        trade.setInstrument(new Instrument());
        trade.setSide(Side.BUY);
        trade.setQuantity(1);
        trade.setPrice(BigDecimal.TEN);
        trade.setTradeType(TradeType.DELIVERY);
        trade.setTradeDate(DATE);
        trade.setStatus(TradeStatus.PENDING);
        return trade;
    }
}
