package com.tradesettle.mapper;

import org.springframework.stereotype.Component;

import com.tradesettle.dto.TradeResponse;
import com.tradesettle.entity.Trade;

@Component
public class TradeMapper {

    public TradeResponse toResponse(Trade trade) {
        return new TradeResponse(
                trade.getId(),
                trade.getUser().getId(),
                trade.getInstrument().getSymbol(),
                trade.getSide(),
                trade.getQuantity(),
                trade.getPrice(),
                trade.getTradeType(),
                trade.getTradeDate(),
                trade.getStatus()
        );
    }
}
