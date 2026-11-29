package com.tradesettle.service;

import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.tradesettle.dto.TradeRequest;
import com.tradesettle.dto.TradeResponse;
import com.tradesettle.entity.TradeStatus;

public interface TradeService {

    TradeResponse placeTrade(Long userId, TradeRequest request);

    Page<TradeResponse> listTrades(Long userId, LocalDate tradeDate, String symbol, TradeStatus status, Pageable pageable);

    TradeResponse getTradeById(Long userId, Long tradeId);
}
