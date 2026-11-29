package com.tradesettle.mapper;

import org.springframework.stereotype.Component;

import com.tradesettle.dto.InstrumentCreateRequest;
import com.tradesettle.dto.InstrumentResponse;
import com.tradesettle.entity.Instrument;

@Component
public class InstrumentMapper {

    public InstrumentResponse toResponse(Instrument instrument) {
        return new InstrumentResponse(
                instrument.getId(),
                instrument.getSymbol(),
                instrument.getName(),
                instrument.getIsin(),
                instrument.getLastPrice()
        );
    }

    public Instrument toEntity(InstrumentCreateRequest request) {
        Instrument instrument = new Instrument();
        instrument.setSymbol(request.symbol());
        instrument.setName(request.name());
        instrument.setIsin(request.isin());
        instrument.setLastPrice(request.lastPrice());
        return instrument;
    }
}
