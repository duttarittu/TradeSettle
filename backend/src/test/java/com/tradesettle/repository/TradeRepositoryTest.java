package com.tradesettle.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Role;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;

// @AutoConfigureTestDatabase(replace = NONE) stops @DataJpaTest from swapping in an
// embedded database: we want the real Postgres container so the filter query (and its
// JOIN on instrument) runs against the same engine production does.
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class TradeRepositoryTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private TradeRepository tradeRepository;

    private User user1;
    private Trade pendingInfyUser1Jan10;
    private Trade settledInfyUser1Jan11;
    private Trade pendingTcsUser1Jan10;

    @BeforeEach
    void setUp() {
        user1 = persistUser("user1@example.com");
        User user2 = persistUser("user2@example.com");
        // Deliberately not real seeded symbols/ISINs (INFY, TCS, ...): V2__seed_instruments.sql
        // runs under @DataJpaTest too, so reusing those would collide on the unique constraints.
        Instrument infy = persistInstrument("TSYM1", "TESTISIN001");
        Instrument tcs = persistInstrument("TSYM2", "TESTISIN002");

        pendingInfyUser1Jan10 = persistTrade(user1, infy, LocalDate.of(2026, 1, 10), TradeStatus.PENDING);
        settledInfyUser1Jan11 = persistTrade(user1, infy, LocalDate.of(2026, 1, 11), TradeStatus.SETTLED);
        pendingTcsUser1Jan10 = persistTrade(user1, tcs, LocalDate.of(2026, 1, 10), TradeStatus.PENDING);
        persistTrade(user2, infy, LocalDate.of(2026, 1, 10), TradeStatus.PENDING); // belongs to a different user

        entityManager.flush();
    }

    private User persistUser(String email) {
        User user = new User();
        user.setName("Test User");
        user.setEmail(email);
        user.setPasswordHash("hash");
        user.setRole(Role.CLIENT);
        return entityManager.persist(user);
    }

    private Instrument persistInstrument(String symbol, String isin) {
        Instrument instrument = new Instrument();
        instrument.setSymbol(symbol);
        instrument.setName(symbol + " Ltd");
        instrument.setIsin(isin);
        instrument.setLastPrice(new BigDecimal("100.00"));
        return entityManager.persist(instrument);
    }

    private Trade persistTrade(User user, Instrument instrument, LocalDate tradeDate, TradeStatus status) {
        Trade trade = new Trade();
        trade.setUser(user);
        trade.setInstrument(instrument);
        trade.setSide(Side.BUY);
        trade.setQuantity(10);
        trade.setPrice(new BigDecimal("100.00"));
        trade.setTradeType(TradeType.DELIVERY);
        trade.setTradeDate(tradeDate);
        trade.setStatus(status);
        return entityManager.persist(trade);
    }

    @Test
    void findAll_filteredByUser_returnsOnlyThatUsersTrades() {
        Specification<Trade> spec = Specification.where(TradeSpecifications.belongsToUser(user1.getId()));

        Page<Trade> result = tradeRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent())
                .extracting(Trade::getId)
                .containsExactlyInAnyOrder(pendingInfyUser1Jan10.getId(), settledInfyUser1Jan11.getId(), pendingTcsUser1Jan10.getId());
    }

    @Test
    void findAll_filteredByUserAndSymbol_returnsOnlyMatchingInstrument() {
        Specification<Trade> spec = Specification.where(TradeSpecifications.belongsToUser(user1.getId()))
                .and(TradeSpecifications.hasSymbol("TSYM1"));

        Page<Trade> result = tradeRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent())
                .extracting(Trade::getId)
                .containsExactlyInAnyOrder(pendingInfyUser1Jan10.getId(), settledInfyUser1Jan11.getId());
    }

    @Test
    void findAll_filteredByUserAndTradeDate_returnsOnlyMatchingDate() {
        Specification<Trade> spec = Specification.where(TradeSpecifications.belongsToUser(user1.getId()))
                .and(TradeSpecifications.hasTradeDate(LocalDate.of(2026, 1, 10)));

        Page<Trade> result = tradeRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent())
                .extracting(Trade::getId)
                .containsExactlyInAnyOrder(pendingInfyUser1Jan10.getId(), pendingTcsUser1Jan10.getId());
    }

    @Test
    void findAll_filteredByUserAndStatus_returnsOnlyMatchingStatus() {
        Specification<Trade> spec = Specification.where(TradeSpecifications.belongsToUser(user1.getId()))
                .and(TradeSpecifications.hasStatus(TradeStatus.SETTLED));

        Page<Trade> result = tradeRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent())
                .extracting(Trade::getId)
                .containsExactly(settledInfyUser1Jan11.getId());
    }

    @Test
    void findAll_combiningAllFilters_returnsExactlyOneMatch() {
        Specification<Trade> spec = Specification.where(TradeSpecifications.belongsToUser(user1.getId()))
                .and(TradeSpecifications.hasSymbol("TSYM1"))
                .and(TradeSpecifications.hasTradeDate(LocalDate.of(2026, 1, 10)))
                .and(TradeSpecifications.hasStatus(TradeStatus.PENDING));

        Page<Trade> result = tradeRepository.findAll(spec, PageRequest.of(0, 10));

        assertThat(result.getContent())
                .extracting(Trade::getId)
                .containsExactly(pendingInfyUser1Jan10.getId());
    }

    @Test
    void findAll_respectsPagination() {
        Pageable firstPageOfOne = PageRequest.of(0, 1);
        Specification<Trade> spec = Specification.where(TradeSpecifications.belongsToUser(user1.getId()));

        Page<Trade> result = tradeRepository.findAll(spec, firstPageOfOne);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getTotalElements()).isEqualTo(3);
        assertThat(result.getTotalPages()).isEqualTo(3);
    }
}
