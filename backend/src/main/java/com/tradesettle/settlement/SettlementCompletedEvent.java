package com.tradesettle.settlement;

import java.time.LocalDate;

public record SettlementCompletedEvent(Long settlementRunId, LocalDate settlementDate) {
}
