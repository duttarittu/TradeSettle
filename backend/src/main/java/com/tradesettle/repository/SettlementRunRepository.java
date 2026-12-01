package com.tradesettle.repository;

import java.time.LocalDate;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tradesettle.entity.SettlementRun;

public interface SettlementRunRepository extends JpaRepository<SettlementRun, Long> {

    Optional<SettlementRun> findBySettlementDate(LocalDate settlementDate);
}
