package com.tradesettle.settlement;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tradesettle.entity.SettlementMode;
import com.tradesettle.exception.SettlementAlreadyRunException;
import com.tradesettle.service.SettlementService;

@ExtendWith(MockitoExtension.class)
class SettlementSchedulerTest {

    @Mock
    private SettlementService settlementService;

    private SettlementScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new SettlementScheduler(settlementService);
    }

    @Test
    void runScheduledSettlement_normalRun_settlesTodayInParallelMode() {
        when(settlementService.runSettlement(any(), eq(SettlementMode.PARALLEL)))
                .thenReturn(null);

        scheduler.runScheduledSettlement();

        verify(settlementService).runSettlement(eq(LocalDate.now()), eq(SettlementMode.PARALLEL));
    }

    @Test
    void runScheduledSettlement_whenAlreadySettled_doesNotThrow() {
        when(settlementService.runSettlement(any(), eq(SettlementMode.PARALLEL)))
                .thenThrow(new SettlementAlreadyRunException("Settlement for " + LocalDate.now() + " has already been run"));

        // Not a failure - an admin may already have run it manually - so the
        // scheduled method must swallow this, not propagate it.
        assertThatCode(scheduler::runScheduledSettlement).doesNotThrowAnyException();
    }

    @Test
    void runScheduledSettlement_whenUnexpectedExceptionIsThrown_doesNotThrow() {
        when(settlementService.runSettlement(any(), eq(SettlementMode.PARALLEL)))
                .thenThrow(new RuntimeException("database connection lost"));

        // Whatever failed, the scheduled method itself must never throw, so a
        // bad run today doesn't cast any doubt on tomorrow's run happening.
        assertThatCode(scheduler::runScheduledSettlement).doesNotThrowAnyException();
    }
}
