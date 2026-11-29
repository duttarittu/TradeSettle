package com.tradesettle.service;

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

    @Override
    public InstrumentResponse getBySymbol(String symbol) {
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

    @Override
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
