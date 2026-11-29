package com.tradesettle.repository;

import java.time.LocalDate;

import org.springframework.data.jpa.domain.Specification;

import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;

public final class TradeSpecifications {

    private TradeSpecifications() {
    }

    public static Specification<Trade> belongsToUser(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    public static Specification<Trade> hasTradeDate(LocalDate tradeDate) {
        return (root, query, cb) -> cb.equal(root.get("tradeDate"), tradeDate);
    }

    public static Specification<Trade> hasSymbol(String symbol) {
        return (root, query, cb) -> cb.equal(root.join("instrument").get("symbol"), symbol);
    }

    public static Specification<Trade> hasStatus(TradeStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }
}
