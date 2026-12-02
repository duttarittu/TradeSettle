package com.tradesettle.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tradesettle.entity.ClientObligation;
import com.tradesettle.entity.SettlementRun;
import com.tradesettle.entity.User;
import com.tradesettle.repository.ClientObligationRepository;
import com.tradesettle.repository.ContractNoteRepository;
import com.tradesettle.repository.SettlementRunRepository;
import com.tradesettle.settlement.ContractNoteWriter;
import com.tradesettle.settlement.SettlementCompletedEvent;

// This is a plain Mockito test calling onSettlementCompleted() directly, not
// through a Spring proxy - @Async never engages here, which is fine: the
// point is the per-client try/catch loop, not the threading (that's proven
// end-to-end by the Awaitility integration test instead).
@ExtendWith(MockitoExtension.class)
class ContractNoteServiceImplTest {

    private static final Long RUN_ID = 9L;

    @Mock
    private SettlementRunRepository settlementRunRepository;
    @Mock
    private ClientObligationRepository clientObligationRepository;
    @Mock
    private ContractNoteRepository contractNoteRepository;
    @Mock
    private ContractNoteWriter contractNoteWriter;

    private ContractNoteServiceImpl contractNoteService;
    private SettlementRun settlementRun;

    @BeforeEach
    void setUp() {
        contractNoteService = new ContractNoteServiceImpl(
                settlementRunRepository, clientObligationRepository, contractNoteRepository, contractNoteWriter);

        settlementRun = new SettlementRun();
        settlementRun.setId(RUN_ID);
        settlementRun.setSettlementDate(LocalDate.of(2026, 3, 1));
        when(settlementRunRepository.findById(RUN_ID)).thenReturn(Optional.of(settlementRun));
    }

    @Test
    void onSettlementCompleted_whenOneClientFails_stillWritesTheOthers() {
        ClientObligation failingObligation = obligationFor(1L);
        ClientObligation okObligationA = obligationFor(2L);
        ClientObligation okObligationB = obligationFor(3L);
        when(clientObligationRepository.findBySettlementRun_Id(RUN_ID))
                .thenReturn(List.of(failingObligation, okObligationA, okObligationB));
        doThrow(new RuntimeException("database write failed"))
                .when(contractNoteWriter).writeAndSave(eq(settlementRun), eq(failingObligation));

        assertThatCode(() -> contractNoteService.onSettlementCompleted(
                        new SettlementCompletedEvent(RUN_ID, settlementRun.getSettlementDate())))
                .doesNotThrowAnyException();

        verify(contractNoteWriter).writeAndSave(any(), eq(failingObligation));
        verify(contractNoteWriter).writeAndSave(any(), eq(okObligationA));
        verify(contractNoteWriter).writeAndSave(any(), eq(okObligationB));
    }

    private ClientObligation obligationFor(Long userId) {
        User user = new User();
        user.setId(userId);

        ClientObligation obligation = new ClientObligation();
        obligation.setUser(user);
        obligation.setTotalBuyValue(BigDecimal.ZERO);
        obligation.setTotalSellValue(BigDecimal.ZERO);
        obligation.setStt(BigDecimal.ZERO);
        obligation.setBrokerage(BigDecimal.ZERO);
        obligation.setExchangeCharges(BigDecimal.ZERO);
        obligation.setSebiFee(BigDecimal.ZERO);
        obligation.setGst(BigDecimal.ZERO);
        obligation.setStampDuty(BigDecimal.ZERO);
        obligation.setTotalCharges(BigDecimal.ZERO);
        obligation.setNetAmount(BigDecimal.ZERO);
        return obligation;
    }
}
