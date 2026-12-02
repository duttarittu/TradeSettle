package com.tradesettle.settlement;

import java.time.LocalDate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.tradesettle.entity.SettlementMode;
import com.tradesettle.exception.SettlementAlreadyRunException;
import com.tradesettle.service.SettlementService;

// matchIfMissing = true: on by default, so an app started without this
// property set still runs its EOD job; tests turn it off explicitly
// (tradesettle.settlement.schedule.enabled=false) rather than relying on the
// cron simply never matching the moment a test happens to run.
@Component
@ConditionalOnProperty(value = "tradesettle.settlement.schedule.enabled", havingValue = "true", matchIfMissing = true)
public class SettlementScheduler {

    private static final Logger log = LoggerFactory.getLogger(SettlementScheduler.class);

    private final SettlementService settlementService;

    public SettlementScheduler(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    // Runs on the dedicated scheduler thread from SchedulingConfig, not on
    // settlementExecutor: this method call returns once runSettlement()
    // returns, but the per-client work it dispatches happens on
    // settle-worker-N threads, same as a manually triggered run.
    @Scheduled(cron = "${tradesettle.settlement.schedule.cron}", zone = "${tradesettle.settlement.schedule.zone}")
    public void runScheduledSettlement() {
        LocalDate today = LocalDate.now();
        try {
            settlementService.runSettlement(today, SettlementMode.PARALLEL);
        } catch (SettlementAlreadyRunException e) {
            // Not a failure: someone (an admin, most likely) already settled
            // today manually before the scheduled time arrived.
            log.info("Scheduled settlement for {} skipped: {}", today, e.getMessage());
        } catch (Exception e) {
            // Whatever this is, it must not escape this method: an uncaught
            // exception here would only stop today's run, since Spring's
            // scheduler keeps scheduling future executions regardless - but
            // logging it ourselves, with the full stack trace, is what makes
            // tomorrow's on-call actually able to diagnose it.
            log.error("Scheduled settlement for {} failed unexpectedly", today, e);
        }
    }
}
