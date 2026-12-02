package com.tradesettle.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.ContractNote;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Role;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.SettlementMode;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;
import com.tradesettle.repository.ContractNoteRepository;
import com.tradesettle.repository.InstrumentRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.repository.UserRepository;
import com.tradesettle.service.SettlementService;

// Uses Awaitility (newly added, test scope only - see pom.xml) to assert on
// an async side effect: runSettlement()'s publishEvent() call returns as
// soon as the SettlementRun row is saved, but
// ContractNoteServiceImpl.onSettlementCompleted runs on the notify-N pool
// some short time after that. A plain assertion immediately after
// runSettlement() would be a race against that background work; Awaitility
// polls until it's done (or times out) instead of guessing a fixed sleep.
@SpringBootTest(properties = "tradesettle.settlement.schedule.enabled=false")
@Testcontainers
class ContractNoteIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    @Autowired
    private SettlementService settlementService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private TradeRepository tradeRepository;
    @Autowired
    private ContractNoteRepository contractNoteRepository;

    @Test
    void settlementCompletion_asynchronouslyWritesAContractNoteForEachClient() {
        LocalDate date = LocalDate.of(2026, 4, 1);
        User buyer = persistUser("cn-buyer@example.com");
        User seller = persistUser("cn-seller@example.com");
        Instrument instrument = persistInstrument("TSYM2", "TESTISIN002");

        persistTrade(buyer, instrument, Side.BUY, 10, "100.00", date);
        persistTrade(seller, instrument, Side.SELL, 10, "100.00", date);

        SettlementRunResponse result = settlementService.runSettlement(date, SettlementMode.PARALLEL);

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(contractNoteRepository.findBySettlementRun_Id(result.id())).hasSize(2));

        List<ContractNote> notes = contractNoteRepository.findBySettlementRun_Id(result.id());
        assertThat(notes).extracting(note -> note.getUser().getId())
                .containsExactlyInAnyOrder(buyer.getId(), seller.getId());
        assertThat(notes).allSatisfy(note -> assertThat(note.getContent()).contains("Net Amount:"));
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
