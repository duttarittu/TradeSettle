package com.tradesettle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import com.tradesettle.dto.InstrumentPriceUpdateRequest;
import com.tradesettle.dto.InstrumentResponse;
import com.tradesettle.entity.Instrument;
import com.tradesettle.repository.InstrumentRepository;

// A real @SpringBootTest, not a unit test: proving caching actually works
// needs the real @Cacheable/@CachePut proxy, the real CacheManager, and a
// real Redis - none of which exist in a plain Mockito test or a @WebMvcTest
// slice (see InstrumentServiceImplTest / InstrumentControllerTest for those,
// neither of which needs Redis at all).
@SpringBootTest(properties = "tradesettle.settlement.schedule.enabled=false")
@Testcontainers
class InstrumentCacheIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    // Spring Boot's Redis service-connection support matches by Docker image
    // name against any Container<?>, so a plain GenericContainer works here -
    // no dedicated Testcontainers Redis module needed.
    @Container
    @ServiceConnection
    static GenericContainer<?> redis = new GenericContainer<>(DockerImageName.parse("redis:7"))
            .withExposedPorts(6379);

    @Autowired
    private InstrumentService instrumentService;

    // Spies on the REAL repository bean: real calls still hit the real
    // (Testcontainers) database, but invocation counts can be verified -
    // the direct way to prove a call did or didn't reach the database.
    @MockitoSpyBean
    private InstrumentRepository instrumentRepository;

    @Test
    void getBySymbol_cachesAcrossCalls_andCachePutRefreshesAfterPriceUpdate() {
        Instrument instrument = new Instrument();
        instrument.setSymbol("TSYM1");
        instrument.setName("TSYM1 Ltd");
        instrument.setIsin("TESTISIN001");
        instrument.setLastPrice(new BigDecimal("100.00"));
        instrumentRepository.save(instrument);

        InstrumentResponse first = instrumentService.getBySymbol("TSYM1");
        assertThat(first.lastPrice()).isEqualByComparingTo("100.00");
        verify(instrumentRepository, times(1)).findBySymbol("TSYM1");

        InstrumentResponse second = instrumentService.getBySymbol("TSYM1");
        assertThat(second.lastPrice()).isEqualByComparingTo("100.00");
        // Still just the one call from before: this second call was a cache hit.
        verify(instrumentRepository, times(1)).findBySymbol("TSYM1");

        instrumentService.updatePrice("TSYM1", new InstrumentPriceUpdateRequest(new BigDecimal("150.00")));
        // updatePrice looks the instrument up itself before saving, so the
        // count goes up by one here - this call is not a getBySymbol miss.
        verify(instrumentRepository, times(2)).findBySymbol("TSYM1");

        InstrumentResponse afterUpdate = instrumentService.getBySymbol("TSYM1");
        assertThat(afterUpdate.lastPrice()).isEqualByComparingTo("150.00");
        // Still 2, not 3: @CachePut already refreshed the cache during
        // updatePrice, so this read never needed to touch the database.
        verify(instrumentRepository, times(2)).findBySymbol("TSYM1");
    }
}
