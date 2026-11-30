package com.tradesettle.service;

import com.tradesettle.dto.PortfolioResponse;

public interface PortfolioService {

    PortfolioResponse getPortfolio(Long userId);
}
