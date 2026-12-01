package com.tradesettle.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tradesettle.entity.ClientObligation;

public interface ClientObligationRepository extends JpaRepository<ClientObligation, Long> {

    List<ClientObligation> findBySettlementRun_Id(Long settlementRunId);
}
