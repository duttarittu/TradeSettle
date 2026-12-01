package com.tradesettle.mapper;

import org.springframework.stereotype.Component;

import com.tradesettle.dto.ClientObligationResponse;
import com.tradesettle.dto.SettlementRunResponse;
import com.tradesettle.entity.ClientObligation;
import com.tradesettle.entity.SettlementRun;

@Component
public class SettlementMapper {

    public SettlementRunResponse toResponse(SettlementRun run) {
        return new SettlementRunResponse(
                run.getId(),
                run.getSettlementDate(),
                run.getStatus(),
                run.getMode(),
                run.getTotalTrades(),
                run.getSettledTrades(),
                run.getFailedTrades(),
                run.getStartedAt(),
                run.getFinishedAt(),
                run.getDurationMs());
    }

    // settlementRun and user are LAZY; calling only getId() on them never
    // triggers initialization, since the foreign key value is already known
    // without hitting the database.
    public ClientObligationResponse toResponse(ClientObligation obligation) {
        return new ClientObligationResponse(
                obligation.getId(),
                obligation.getSettlementRun().getId(),
                obligation.getUser().getId(),
                obligation.getTotalBuyValue(),
                obligation.getTotalSellValue(),
                obligation.getStt(),
                obligation.getBrokerage(),
                obligation.getExchangeCharges(),
                obligation.getSebiFee(),
                obligation.getGst(),
                obligation.getStampDuty(),
                obligation.getTotalCharges(),
                obligation.getNetAmount());
    }
}
