package com.tradesettle.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.tradesettle.dto.InstrumentCreateRequest;
import com.tradesettle.dto.InstrumentPriceUpdateRequest;
import com.tradesettle.dto.InstrumentResponse;

public interface InstrumentService {

    Page<InstrumentResponse> list(Pageable pageable);

    InstrumentResponse getBySymbol(String symbol);

    InstrumentResponse create(InstrumentCreateRequest request);

    InstrumentResponse updatePrice(String symbol, InstrumentPriceUpdateRequest request);
}
