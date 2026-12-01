package com.tradesettle.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;

public interface TradeRepository extends JpaRepository<Trade, Long>, JpaSpecificationExecutor<Trade> {

    Optional<Trade> findByIdAndUser_Id(Long id, Long userId);

    // JOIN FETCH pulls user and instrument into the same query, in the calling
    // thread's transaction, before any trade is handed to a settlement worker
    // thread. Without it these would be LAZY proxies tied to this thread's
    // Hibernate session; a worker thread touching trade.getUser() after that
    // session closes (or concurrently with this thread) would hit a
    // LazyInitializationException, or worse, undefined behaviour from two
    // threads sharing one non-thread-safe Session.
    @Query("select t from Trade t join fetch t.user join fetch t.instrument "
            + "where t.status = :status and t.tradeDate = :tradeDate")
    List<Trade> findByStatusAndTradeDateFetchingUserAndInstrument(@Param("status") TradeStatus status,
                                                                   @Param("tradeDate") LocalDate tradeDate);
}
