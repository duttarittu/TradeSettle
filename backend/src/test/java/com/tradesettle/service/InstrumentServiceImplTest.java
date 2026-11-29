package com.tradesettle.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import com.tradesettle.dto.InstrumentCreateRequest;
import com.tradesettle.dto.InstrumentPriceUpdateRequest;
import com.tradesettle.dto.InstrumentResponse;
import com.tradesettle.entity.Instrument;
import com.tradesettle.exception.DuplicateResourceException;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.mapper.InstrumentMapper;
import com.tradesettle.repository.InstrumentRepository;

// InstrumentMapper has no dependencies of its own, so it's used as a real
// instance here rather than mocked: that keeps the test honest about what
// actually gets returned instead of asserting on a stub's canned value.
@ExtendWith(MockitoExtension.class)
class InstrumentServiceImplTest {

    @Mock
    private InstrumentRepository instrumentRepository;

    private final InstrumentMapper instrumentMapper = new InstrumentMapper();

    private InstrumentServiceImpl instrumentService;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        instrumentService = new InstrumentServiceImpl(instrumentRepository, instrumentMapper);
    }

    private Instrument sampleInstrument() {
        Instrument instrument = new Instrument();
        instrument.setId(1L);
        instrument.setSymbol("INFY");
        instrument.setName("Infosys Ltd");
        instrument.setIsin("INE009A01021");
        instrument.setLastPrice(new BigDecimal("1850.00"));
        return instrument;
    }

    @Test
    void list_whenInstrumentsExist_returnsMappedPage() {
        Pageable pageable = PageRequest.of(0, 10);
        when(instrumentRepository.findAll(pageable)).thenReturn(new PageImpl<>(List.of(sampleInstrument())));

        var result = instrumentService.list(pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).symbol()).isEqualTo("INFY");
    }

    @Test
    void getBySymbol_whenFound_returnsInstrument() {
        when(instrumentRepository.findBySymbol("INFY")).thenReturn(Optional.of(sampleInstrument()));

        InstrumentResponse response = instrumentService.getBySymbol("INFY");

        assertThat(response.symbol()).isEqualTo("INFY");
        assertThat(response.lastPrice()).isEqualTo(new BigDecimal("1850.00"));
    }

    @Test
    void getBySymbol_whenNotFound_throwsResourceNotFoundException() {
        when(instrumentRepository.findBySymbol("MISSING")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> instrumentService.getBySymbol("MISSING"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void create_whenSymbolUnique_savesAndReturnsInstrument() {
        InstrumentCreateRequest request =
                new InstrumentCreateRequest("TCS", "Tata Consultancy Services Ltd", "INE467B01029", new BigDecimal("4100.00"));
        when(instrumentRepository.findBySymbol("TCS")).thenReturn(Optional.empty());
        when(instrumentRepository.save(any(Instrument.class))).thenAnswer(invocation -> {
            Instrument toSave = invocation.getArgument(0);
            toSave.setId(2L);
            return toSave;
        });

        InstrumentResponse response = instrumentService.create(request);

        assertThat(response.id()).isEqualTo(2L);
        assertThat(response.symbol()).isEqualTo("TCS");
    }

    @Test
    void create_whenSymbolAlreadyExists_throwsDuplicateResourceException() {
        InstrumentCreateRequest request =
                new InstrumentCreateRequest("INFY", "Infosys Ltd", "INE009A01021", new BigDecimal("1850.00"));
        when(instrumentRepository.findBySymbol("INFY")).thenReturn(Optional.of(sampleInstrument()));

        assertThatThrownBy(() -> instrumentService.create(request))
                .isInstanceOf(DuplicateResourceException.class);

        verify(instrumentRepository, never()).save(any());
    }

    @Test
    void updatePrice_whenFound_updatesAndReturnsInstrument() {
        Instrument existing = sampleInstrument();
        when(instrumentRepository.findBySymbol("INFY")).thenReturn(Optional.of(existing));
        when(instrumentRepository.save(existing)).thenReturn(existing);

        InstrumentResponse response = instrumentService.updatePrice("INFY", new InstrumentPriceUpdateRequest(new BigDecimal("1900.00")));

        assertThat(response.lastPrice()).isEqualTo(new BigDecimal("1900.00"));
    }

    @Test
    void updatePrice_whenNotFound_throwsResourceNotFoundException() {
        when(instrumentRepository.findBySymbol("MISSING")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> instrumentService.updatePrice("MISSING", new InstrumentPriceUpdateRequest(new BigDecimal("10.00"))))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
