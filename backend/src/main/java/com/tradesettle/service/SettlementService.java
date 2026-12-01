package com.tradesettle.service;

import java.time.LocalDate;

import com.tradesettle.entity.SettlementMode;
import com.tradesettle.entity.SettlementRun;

public interface SettlementService {

    SettlementRun runSettlement(LocalDate date, SettlementMode mode);
}
