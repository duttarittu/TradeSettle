package com.tradesettle.service;

import java.time.LocalDate;

import com.tradesettle.dto.DevGenerateTradesResponse;

public interface DevDataService {

    DevGenerateTradesResponse generateTrades(int users, int tradesPerUser, LocalDate date);
}
