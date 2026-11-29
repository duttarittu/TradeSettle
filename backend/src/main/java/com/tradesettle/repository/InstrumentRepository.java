package com.tradesettle.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tradesettle.entity.Instrument;

public interface InstrumentRepository extends JpaRepository<Instrument, Long> {

    Optional<Instrument> findBySymbol(String symbol);
}
