package com.tradesettle.settlement;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.tradesettle.dto.ClientObligationResponse;
import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Role;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.SettlementMode;
import com.tradesettle.entity.SettlementStatus;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;
import com.tradesettle.exception.SettlementAlreadyRunException;
import com.tradesettle.repository.InstrumentRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.repository.UserRepository;
import com.tradesettle.service.SettlementService;

// Full application context against a real Postgres container (not @DataJpaTest):
// the orchestrator needs the real executor bean, the real ChargesService/
// calculators, and ClientSettlementProcessor's real transactional behaviour, not
// a JPA-only slice. Deliberately not @Transactional - the concurrency test needs
// two real application threads committing independently, not one test-bound
// transaction shared between them. The scheduled job is disabled here too, so
// it never fires against today's real date while this test is running.
@SpringBootTest(properties = "tradesettle.settlement.schedule.enabled=false")
@Testcontainers
class SettlementIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private TradeRepository tradeRepository;
    @Autowired
    private SettlementService settlementService;

    @Test
    void runSettlement_parallel_settlesEveryTradeAndSavesObligations() {
        LocalDate date = LocalDate.of(2026, 3, 1);
        User buyer = persistUser("buyer@example.com");
        User seller = persistUser("seller@example.com");
        Instrument instrument = persistInstrument("TSYM1", "TESTISIN001");

        persistTrade(buyer, instrument, Side.BUY, 100, "1500.00", date);
        persistTrade(seller, instrument, Side.SELL, 100, "1500.00", date);

        SettlementRunResponse result = settlementService.runSettlement(date, SettlementMode.PARALLEL);

        assertThat(result.status()).isEqualTo(SettlementStatus.COMPLETED);
        assertThat(result.totalTrades()).isEqualTo(2);
        assertThat(result.settledTrades()).isEqualTo(2);
        assertThat(result.failedTrades()).isEqualTo(0);

        List<Trade> settledTrades = tradeRepository.findByStatusAndTradeDateFetchingUserAndInstrument(
                TradeStatus.SETTLED, date);
        assertThat(settledTrades).hasSize(2);

        List<ClientObligationResponse> obligations = settlementService.getObligations(date);
        assertThat(obligations).hasSize(2);

        ClientObligationResponse buyerObligation = obligations.stream()
                .filter(o -> o.userId().equals(buyer.getId())).findFirst().orElseThrow();
        ClientObligationResponse sellerObligation = obligations.stream()
                .filter(o -> o.userId().equals(seller.getId())).findFirst().orElseThrow();

        // Known-good numbers from ChargesServiceImplTest for qty=100, price=1500.00,
        // DELIVERY: buy-side total charges 202.39, sell-side total charges 179.89.
        assertThat(buyerObligation.netAmount()).isEqualByComparingTo("-150202.39");
        assertThat(sellerObligation.netAmount()).isEqualByComparingTo("149820.11");
    }

    @Test
    void runSettlement_calledConcurrentlyForSameDate_onlyOneSucceeds() throws InterruptedException {
        LocalDate raceDate = LocalDate.of(2026, 3, 2);
        CountDownLatch readyLatch = new CountDownLatch(2);
        CountDownLatch startLatch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();

        Runnable attempt = () -> {
            readyLatch.countDown();
            awaitUninterruptibly(startLatch);
            try {
                settlementService.runSettlement(raceDate, SettlementMode.PARALLEL);
                successCount.incrementAndGet();
            } catch (SettlementAlreadyRunException e) {
                conflictCount.incrementAndGet();
            }
        };

        Thread first = new Thread(attempt);
        Thread second = new Thread(attempt);
        first.start();
        second.start();
        readyLatch.await();
        startLatch.countDown();
        first.join();
        second.join();

        assertThat(successCount.get()).isEqualTo(1);
        assertThat(conflictCount.get()).isEqualTo(1);
    }

    private void awaitUninterruptibly(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private User persistUser(String email) {
        User user = new User();
        user.setName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hash");
        user.setRole(Role.CLIENT);
        return userRepository.save(user);
    }

    private Instrument persistInstrument(String symbol, String isin) {
        Instrument instrument = new Instrument();
        instrument.setSymbol(symbol);
        instrument.setName(symbol + " Ltd");
        instrument.setIsin(isin);
        instrument.setLastPrice(new BigDecimal("100.00"));
        return instrumentRepository.save(instrument);
    }

    private void persistTrade(User user, Instrument instrument, Side side, int quantity, String price, LocalDate date) {
        Trade trade = new Trade();
        trade.setUser(user);
        trade.setInstrument(instrument);
        trade.setSide(side);
        trade.setQuantity(quantity);
        trade.setPrice(new BigDecimal(price));
        trade.setTradeType(TradeType.DELIVERY);
        trade.setTradeDate(date);
        trade.setStatus(TradeStatus.PENDING);
        tradeRepository.save(trade);
    }
}
