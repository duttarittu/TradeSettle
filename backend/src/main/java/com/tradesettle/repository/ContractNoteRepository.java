package com.tradesettle.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tradesettle.entity.ContractNote;

public interface ContractNoteRepository extends JpaRepository<ContractNote, Long> {

    List<ContractNote> findBySettlementRun_Id(Long settlementRunId);

    List<ContractNote> findByUser_IdAndSettlementRun_SettlementDateOrderByCreatedAtDesc(Long userId, LocalDate settlementDate);
}
