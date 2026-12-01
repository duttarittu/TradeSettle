package com.tradesettle.settlement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.tradesettle.dto.ChargeBreakdown;
import com.tradesettle.entity.ClientObligation;
import com.tradesettle.entity.SettlementRun;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.User;
import com.tradesettle.repository.ClientObligationRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.service.ChargesService;

// Settles exactly one client's trades per call, so the caller (the settlement
// orchestrator, running this on an executor thread per client) can treat each
// client as an independent unit of work.
//
// IMPORTANT caller contract: settleClient() and markTradesFailed() must be
// called as two separate, external calls on the orchestrator's injected
// ClientSettlementProcessor reference, e.g.
//
//   try {
//       processor.settleClient(run, userId, trades);
//   } catch (Exception e) {
//       processor.markTradesFailed(userId, tradeIds, e);
//   }
//
// settleClient() must never catch its own exception and call
// this.markTradesFailed(...) from inside itself - see the class-level
// explanation below for why that self-invocation would silently skip
// @Transactional(REQUIRES_NEW).
@Component
public class ClientSettlementProcessor {

    private static final Logger log = LoggerFactory.getLogger(ClientSettlementProcessor.class);
    private static final int SCALE = 2;

    private final ChargesService chargesService;
    private final ClientObligationRepository clientObligationRepository;
    private final TradeRepository tradeRepository;

    public ClientSettlementProcessor(ChargesService chargesService,
                                      ClientObligationRepository clientObligationRepository,
                                      TradeRepository tradeRepository) {
        this.chargesService = chargesService;
        this.clientObligationRepository = clientObligationRepository;
        this.tradeRepository = tradeRepository;
    }

    // One transaction for this client only: if any trade's charge calculation
    // or the final save fails, every change made in this method - the SETTLED
    // status on every trade already processed, the ClientObligation insert -
    // rolls back together. Other clients run in their own transactions on
    // their own threads and are completely unaffected.
    @Transactional
    public ClientObligation settleClient(SettlementRun settlementRun, Long userId, List<Trade> trades) {
        if (trades.isEmpty()) {
            throw new IllegalArgumentException("Cannot settle an empty trade list for user " + userId);
        }

        BigDecimal totalBuyValue = BigDecimal.ZERO;
        BigDecimal totalSellValue = BigDecimal.ZERO;
        BigDecimal stt = BigDecimal.ZERO;
        BigDecimal brokerage = BigDecimal.ZERO;
        BigDecimal exchangeCharges = BigDecimal.ZERO;
        BigDecimal sebiFee = BigDecimal.ZERO;
        BigDecimal stampDuty = BigDecimal.ZERO;
        BigDecimal gst = BigDecimal.ZERO;
        BigDecimal totalCharges = BigDecimal.ZERO;

        for (Trade trade : trades) {
            ChargeBreakdown charges = chargesService.calculateCharges(
                    trade.getSide(), trade.getTradeType(), trade.getQuantity(), trade.getPrice());
            BigDecimal tradeValue = trade.getPrice().multiply(BigDecimal.valueOf(trade.getQuantity()));

            if (trade.getSide() == Side.BUY) {
                totalBuyValue = totalBuyValue.add(tradeValue);
            } else {
                totalSellValue = totalSellValue.add(tradeValue);
            }
            stt = stt.add(charges.stt());
            brokerage = brokerage.add(charges.brokerage());
            exchangeCharges = exchangeCharges.add(charges.exchangeTransactionCharge());
            sebiFee = sebiFee.add(charges.sebiFee());
            stampDuty = stampDuty.add(charges.stampDuty());
            gst = gst.add(charges.gst());
            totalCharges = totalCharges.add(charges.totalCharges());

            trade.setStatus(TradeStatus.SETTLED);
        }

        totalBuyValue = totalBuyValue.setScale(SCALE, RoundingMode.HALF_UP);
        totalSellValue = totalSellValue.setScale(SCALE, RoundingMode.HALF_UP);
        totalCharges = totalCharges.setScale(SCALE, RoundingMode.HALF_UP);
        // Net to the client: what they sold for, minus what they bought for, minus
        // every charge. Positive = client receives; negative = client pays.
        BigDecimal netAmount = totalSellValue.subtract(totalBuyValue).subtract(totalCharges)
                .setScale(SCALE, RoundingMode.HALF_UP);

        // trades were loaded with the user already JOIN FETCHed, so this never
        // triggers a lazy lookup (and couldn't, safely, on a worker thread anyway).
        User user = trades.get(0).getUser();

        ClientObligation obligation = new ClientObligation();
        obligation.setSettlementRun(settlementRun);
        obligation.setUser(user);
        obligation.setTotalBuyValue(totalBuyValue);
        obligation.setTotalSellValue(totalSellValue);
        obligation.setStt(stt.setScale(SCALE, RoundingMode.HALF_UP));
        obligation.setBrokerage(brokerage.setScale(SCALE, RoundingMode.HALF_UP));
        obligation.setExchangeCharges(exchangeCharges.setScale(SCALE, RoundingMode.HALF_UP));
        obligation.setSebiFee(sebiFee.setScale(SCALE, RoundingMode.HALF_UP));
        obligation.setStampDuty(stampDuty.setScale(SCALE, RoundingMode.HALF_UP));
        obligation.setGst(gst.setScale(SCALE, RoundingMode.HALF_UP));
        obligation.setTotalCharges(totalCharges);
        obligation.setNetAmount(netAmount);

        ClientObligation saved = clientObligationRepository.save(obligation);
        tradeRepository.saveAll(trades);
        return saved;
    }

    // REQUIRES_NEW suspends whatever transaction is active on the calling thread
    // (there normally isn't one here - see the class-level note) and starts a
    // brand new one that commits independently. That's what lets this update
    // survive even though it's only reached because settleClient()'s own
    // transaction is being rolled back: a plain @Transactional method called
    // after a rollback would either join a transaction already marked
    // rollback-only, or find none at all, and the FAILED status would either
    // throw or never actually commit.
    //
    // Re-fetching by id rather than reusing the Trade instances settleClient()
    // mutated is deliberate: those instances belong to the rolled-back
    // transaction's persistence context. Hibernate rolls back the database rows,
    // not the in-memory objects - trade.getStatus() on them could still read
    // SETTLED. Loading fresh entities in this new transaction guarantees we
    // mark the real, pre-settlement state as FAILED, not a stale in-memory one.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markTradesFailed(Long userId, List<Long> tradeIds, Exception cause) {
        log.error("Settlement failed for user {}: marking {} trade(s) as FAILED", userId, tradeIds.size(), cause);

        List<Trade> trades = tradeRepository.findAllById(tradeIds);
        trades.forEach(trade -> trade.setStatus(TradeStatus.FAILED));
        tradeRepository.saveAll(trades);
    }
}
