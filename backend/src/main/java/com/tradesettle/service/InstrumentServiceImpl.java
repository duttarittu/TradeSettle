package com.tradesettle.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import com.tradesettle.dto.InstrumentCreateRequest;
import com.tradesettle.dto.InstrumentPriceUpdateRequest;
import com.tradesettle.dto.InstrumentResponse;
import com.tradesettle.entity.Instrument;
import com.tradesettle.exception.DuplicateResourceException;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.mapper.InstrumentMapper;
import com.tradesettle.repository.InstrumentRepository;

@Service
public class InstrumentServiceImpl implements InstrumentService {

    private static final Logger log = LoggerFactory.getLogger(InstrumentServiceImpl.class);
    private static final String INSTRUMENTS_CACHE = "instruments";

    private final InstrumentRepository instrumentRepository;
    private final InstrumentMapper instrumentMapper;

    public InstrumentServiceImpl(InstrumentRepository instrumentRepository, InstrumentMapper instrumentMapper) {
        this.instrumentRepository = instrumentRepository;
        this.instrumentMapper = instrumentMapper;
    }

    @Override
    public Page<InstrumentResponse> list(Pageable pageable) {
        return instrumentRepository.findAll(pageable).map(instrumentMapper::toResponse);
    }

    // Caches the DTO, not the entity: InstrumentResponse is a plain, already-
    // mapped record with no lazy associations or Hibernate proxy state to
    // break on deserialization - exactly what a JSON cache entry should hold.
    @Override
    @Cacheable(cacheNames = INSTRUMENTS_CACHE, key = "#symbol")
    public InstrumentResponse getBySymbol(String symbol) {
        log.debug("Cache miss for instrument '{}': querying the database", symbol);
        return instrumentMapper.toResponse(findBySymbolOrThrow(symbol));
    }

    @Override
    public InstrumentResponse create(InstrumentCreateRequest request) {
        instrumentRepository.findBySymbol(request.symbol()).ifPresent(existing -> {
            throw new DuplicateResourceException("Instrument with symbol '" + request.symbol() + "' already exists");
        });
        Instrument saved = instrumentRepository.save(instrumentMapper.toEntity(request));
        return instrumentMapper.toResponse(saved);
    }

    // @CachePut, not @CacheEvict: this method already computes the exact,
    // correct, fresh value getBySymbol would otherwise have to re-fetch from
    // the database on the very next call. Evicting would leave the cache
    // empty until that next read repopulates it - a guaranteed DB hit right
    // after every price update, for data we already had in hand. @CachePut
    // always runs the method and then unconditionally stores its return value
    // under the same key getBySymbol reads from, so the cache is correct
    // immediately, with no gap.
    @Override
    @CachePut(cacheNames = INSTRUMENTS_CACHE, key = "#symbol")
    public InstrumentResponse updatePrice(String symbol, InstrumentPriceUpdateRequest request) {
        Instrument instrument = findBySymbolOrThrow(symbol);
        instrument.setLastPrice(request.lastPrice());
        return instrumentMapper.toResponse(instrumentRepository.save(instrument));
    }

    private Instrument findBySymbolOrThrow(String symbol) {
        return instrumentRepository.findBySymbol(symbol)
                .orElseThrow(() -> new ResourceNotFoundException("Instrument with symbol '" + symbol + "' not found"));
    }
}
