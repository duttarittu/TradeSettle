package com.tradesettle.entity;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "settlement_runs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SettlementRun {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // UNIQUE at the DB level is what actually enforces "a date can only be
    // settled once"; the service layer checks first to fail fast with a clean
    // error, but the constraint is the real guarantee under concurrent requests.
    @Column(name = "settlement_date", nullable = false, unique = true)
    private LocalDate settlementDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SettlementStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SettlementMode mode;

    @Column(name = "total_trades", nullable = false)
    private Integer totalTrades;

    @Column(name = "settled_trades", nullable = false)
    private Integer settledTrades;

    @Column(name = "failed_trades", nullable = false)
    private Integer failedTrades;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "duration_ms")
    private Long durationMs;
}
