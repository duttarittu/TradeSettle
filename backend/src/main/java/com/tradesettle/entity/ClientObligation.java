package com.tradesettle.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "client_obligations",
        uniqueConstraints = @UniqueConstraint(columnNames = {"settlement_run_id", "user_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ClientObligation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "settlement_run_id", nullable = false)
    private SettlementRun settlementRun;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "total_buy_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalBuyValue;

    @Column(name = "total_sell_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalSellValue;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal stt;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal brokerage;

    @Column(name = "exchange_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal exchangeCharges;

    @Column(name = "sebi_fee", nullable = false, precision = 15, scale = 2)
    private BigDecimal sebiFee;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal gst;

    @Column(name = "stamp_duty", nullable = false, precision = 15, scale = 2)
    private BigDecimal stampDuty;

    @Column(name = "total_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCharges;

    // Positive = client receives (net seller); negative = client pays (net buyer).
    @Column(name = "net_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal netAmount;
}
