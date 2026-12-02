package com.tradesettle.service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.tradesettle.dto.ClientObligationResponse;
import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.SettlementMode;
import com.tradesettle.entity.SettlementRun;
import com.tradesettle.entity.SettlementStatus;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.exception.SettlementAlreadyRunException;
import com.tradesettle.mapper.SettlementMapper;
import com.tradesettle.repository.ClientObligationRepository;
import com.tradesettle.repository.SettlementRunRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.settlement.ClientSettlementProcessor;
import com.tradesettle.settlement.SettlementCompletedEvent;

@Service
public class SettlementServiceImpl implements SettlementService {

    private static final Logger log = LoggerFactory.getLogger(SettlementServiceImpl.class);

    private final TradeRepository tradeRepository;
    private final SettlementRunRepository settlementRunRepository;
    private final ClientObligationRepository clientObligationRepository;
    private final ClientSettlementProcessor clientSettlementProcessor;
    private final ExecutorService settlementExecutor;
    private final SettlementMapper settlementMapper;
    private final ApplicationEventPublisher eventPublisher;

    public SettlementServiceImpl(TradeRepository tradeRepository,
                                  SettlementRunRepository settlementRunRepository,
                                  ClientObligationRepository clientObligationRepository,
                                  ClientSettlementProcessor clientSettlementProcessor,
                                  ExecutorService settlementExecutor,
                                  SettlementMapper settlementMapper,
                                  ApplicationEventPublisher eventPublisher) {
        this.tradeRepository = tradeRepository;
        this.settlementRunRepository = settlementRunRepository;
        this.clientObligationRepository = clientObligationRepository;
        this.clientSettlementProcessor = clientSettlementProcessor;
        this.settlementExecutor = settlementExecutor;
        this.settlementMapper = settlementMapper;
        this.eventPublisher = eventPublisher;
    }

    // Deliberately NOT @Transactional: every step below already manages its own
    // transaction at the right granularity (the single-row save in startRun/
    // finishRun via the repository's own transactional proxy, and each client's
    // settlement via ClientSettlementProcessor's own proxy). Wrapping the whole
    // orchestration - including the executor fan-out and join() - in one
    // transaction would hold a single connection open for the entire run and
    // buys nothing, since worker threads can't inherit this thread's
    // transaction anyway.
    @Override
    public SettlementRunResponse runSettlement(LocalDate date, SettlementMode mode) {
        SettlementRun run = startRun(date, mode);
        Instant startedAt = run.getStartedAt();

        List<Trade> pendingTrades =
                tradeRepository.findByStatusAndTradeDateFetchingUserAndInstrument(TradeStatus.PENDING, date);
        Map<Long, List<Trade>> tradesByUser = pendingTrades.stream()
                .collect(Collectors.groupingBy(trade -> trade.getUser().getId()));

        SettlementCounts counts = mode == SettlementMode.PARALLEL
                ? settleInParallel(run, tradesByUser)
                : settleSequentially(run, tradesByUser);

        SettlementRun finished = finishRun(run, pendingTrades.size(), counts, startedAt);
        return settlementMapper.toResponse(finished);
    }

    @Override
    public SettlementRunResponse getRun(LocalDate date) {
        return settlementMapper.toResponse(findRunByDate(date));
    }

    @Override
    public List<ClientObligationResponse> getObligations(LocalDate date) {
        SettlementRun run = findRunByDate(date);
        return clientObligationRepository.findBySettlementRun_Id(run.getId()).stream()
                .map(settlementMapper::toResponse)
                .toList();
    }

    private SettlementRun findRunByDate(LocalDate date) {
        return settlementRunRepository.findBySettlementDate(date)
                .orElseThrow(() -> new ResourceNotFoundException("No settlement run found for date " + date));
    }

    // Insert-first, ask-forgiveness-later: we don't SELECT for an existing run
    // before inserting, because that check-then-insert gap is exactly where two
    // concurrent calls for the same date could both pass the check and both
    // start. Attempting the insert directly and catching the UNIQUE constraint
    // violation on settlement_date is what actually makes this safe under
    // concurrency - the database, not this code, is the source of truth.
    private SettlementRun startRun(LocalDate date, SettlementMode mode) {
        SettlementRun run = new SettlementRun();
        run.setSettlementDate(date);
        run.setStatus(SettlementStatus.RUNNING);
        run.setMode(mode);
        run.setTotalTrades(0);
        run.setSettledTrades(0);
        run.setFailedTrades(0);
        run.setStartedAt(Instant.now());

        try {
            return settlementRunRepository.save(run);
        } catch (DataIntegrityViolationException e) {
            throw new SettlementAlreadyRunException("Settlement for " + date + " has already been run");
        }
    }

    private SettlementRun finishRun(SettlementRun run, int totalTrades, SettlementCounts counts, Instant startedAt) {
        Instant finishedAt = Instant.now();
        run.setTotalTrades(totalTrades);
        run.setSettledTrades(counts.settled());
        run.setFailedTrades(counts.failed());
        run.setFinishedAt(finishedAt);
        run.setDurationMs(Duration.between(startedAt, finishedAt).toMillis());
        run.setStatus(SettlementStatus.COMPLETED);

        SettlementRun saved = settlementRunRepository.save(run);

        log.info("Settlement for {} completed in {} mode: {} trade(s) total, {} settled, {} failed, took {} ms",
                run.getSettlementDate(), run.getMode(), totalTrades, counts.settled(), counts.failed(), run.getDurationMs());

        // Published synchronously, but the listener runs @Async on its own
        // pool - this call returns immediately regardless of how long
        // building every client's contract note takes.
        eventPublisher.publishEvent(new SettlementCompletedEvent(saved.getId(), saved.getSettlementDate()));

        return saved;
    }

    // One CompletableFuture per client, all submitted to the same fixed-size
    // settlementExecutor: that pool size is the real cap on how many clients
    // settle at once, regardless of how many client groups there are. .handle()
    // is attached directly to the supplyAsync stage, so it runs whether that
    // stage completed normally or exceptionally and always produces a normal
    // result - a failing client's exception never escapes past this method, so
    // allOf().join() only ever waits for completion, never throws because one
    // client failed.
    private SettlementCounts settleInParallel(SettlementRun run, Map<Long, List<Trade>> tradesByUser) {
        List<CompletableFuture<Integer>> futures = tradesByUser.entrySet().stream()
                .map(entry -> settleClientAsync(run, entry.getKey(), entry.getValue()))
                .toList();

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        return tally(futures.stream().map(CompletableFuture::join).toList());
    }

    private CompletableFuture<Integer> settleClientAsync(SettlementRun run, Long userId, List<Trade> trades) {
        return CompletableFuture
                .supplyAsync(() -> {
                    clientSettlementProcessor.settleClient(run, userId, trades);
                    return trades.size();
                }, settlementExecutor)
                .handle((settledCount, ex) -> {
                    if (ex == null) {
                        return settledCount;
                    }
                    markFailed(userId, trades, ex);
                    return -trades.size();
                });
    }

    // Same per-client work as the parallel path, but run one at a time on the
    // calling thread - no executor, no concurrency - purely so its total time
    // can be compared against the parallel run for the same date's trades.
    private SettlementCounts settleSequentially(SettlementRun run, Map<Long, List<Trade>> tradesByUser) {
        int settledTrades = 0;
        int failedTrades = 0;
        for (Map.Entry<Long, List<Trade>> entry : tradesByUser.entrySet()) {
            Long userId = entry.getKey();
            List<Trade> trades = entry.getValue();
            try {
                clientSettlementProcessor.settleClient(run, userId, trades);
                settledTrades += trades.size();
            } catch (Exception ex) {
                markFailed(userId, trades, ex);
                failedTrades += trades.size();
            }
        }
        return new SettlementCounts(settledTrades, failedTrades);
    }

    private void markFailed(Long userId, List<Trade> trades, Throwable ex) {
        List<Long> tradeIds = trades.stream().map(Trade::getId).toList();
        Exception cause = ex instanceof Exception exception ? exception : new RuntimeException(ex);
        clientSettlementProcessor.markTradesFailed(userId, tradeIds, cause);
    }

    private SettlementCounts tally(List<Integer> signedCounts) {
        int settled = 0;
        int failed = 0;
        for (int signedCount : signedCounts) {
            if (signedCount >= 0) {
                settled += signedCount;
            } else {
                failed += -signedCount;
            }
        }
        return new SettlementCounts(settled, failed);
    }

    private record SettlementCounts(int settled, int failed) {
    }
}
