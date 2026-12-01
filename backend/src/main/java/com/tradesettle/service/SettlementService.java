package com.tradesettle.service;

import java.time.LocalDate;
import java.util.List;

import com.tradesettle.dto.ClientObligationResponse;
import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.SettlementMode;

public interface SettlementService {

    SettlementRunResponse runSettlement(LocalDate date, SettlementMode mode);

    SettlementRunResponse getRun(LocalDate date);

    List<ClientObligationResponse> getObligations(LocalDate date);
}
