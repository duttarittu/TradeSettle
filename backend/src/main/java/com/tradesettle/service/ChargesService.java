package com.tradesettle.service;

import java.math.BigDecimal;

import com.tradesettle.dto.ChargeBreakdown;
import com.tradesettle.dto.ChargesPreviewRequest;
import com.tradesettle.dto.ChargesPreviewResponse;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.TradeType;

public interface ChargesService {

    ChargeBreakdown calculateCharges(Side side, TradeType tradeType, int quantity, BigDecimal price);

    ChargesPreviewResponse preview(ChargesPreviewRequest request);
}
