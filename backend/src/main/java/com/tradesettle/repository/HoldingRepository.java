package com.tradesettle.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tradesettle.entity.Holding;

import jakarta.persistence.LockModeType;

public interface HoldingRepository extends JpaRepository<Holding, Long> {

    // PESSIMISTIC_WRITE serializes concurrent trades against the same holding row, so two
    // simultaneous sell requests can't both read the pre-update quantity and both pass the
    // "enough held" check (a lost-update race @Transactional alone does not prevent).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Holding h where h.user.id = :userId and h.instrument.id = :instrumentId")
    Optional<Holding> findByUserIdAndInstrumentIdForUpdate(@Param("userId") Long userId,
                                                            @Param("instrumentId") Long instrumentId);

    List<Holding> findByUserId(Long userId);
}
