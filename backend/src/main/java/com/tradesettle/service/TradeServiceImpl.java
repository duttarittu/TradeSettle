package com.tradesettle.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tradesettle.dto.TradeRequest;
import com.tradesettle.dto.TradeResponse;
import com.tradesettle.entity.Holding;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;
import com.tradesettle.exception.InsufficientHoldingException;
import com.tradesettle.exception.ResourceNotFoundException;
import com.tradesettle.mapper.TradeMapper;
import com.tradesettle.repository.HoldingRepository;
import com.tradesettle.repository.InstrumentRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.repository.TradeSpecifications;
import com.tradesettle.repository.UserRepository;

@Service
public class TradeServiceImpl implements TradeService {

    private static final int MONEY_SCALE = 2;

    private final TradeRepository tradeRepository;
    private final HoldingRepository holdingRepository;
    private final UserRepository userRepository;
    private final InstrumentRepository instrumentRepository;
    private final TradeMapper tradeMapper;

    public TradeServiceImpl(TradeRepository tradeRepository,
                             HoldingRepository holdingRepository,
                             UserRepository userRepository,
                             InstrumentRepository instrumentRepository,
                             TradeMapper tradeMapper) {
        this.tradeRepository = tradeRepository;
        this.holdingRepository = holdingRepository;
        this.userRepository = userRepository;
        this.instrumentRepository = instrumentRepository;
        this.tradeMapper = tradeMapper;
    }

    // @Transactional makes the holding mutation and the trade insert one atomic unit: if
    // the trade insert fails after a holding was already adjusted (or vice versa), the
    // whole thing rolls back instead of leaving holdings and the trade ledger out of sync.
    @Override
    @Transactional
    public TradeResponse placeTrade(Long userId, TradeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User with id " + userId + " not found"));
        Instrument instrument = instrumentRepository.findBySymbol(request.symbol())
                .orElseThrow(() -> new ResourceNotFoundException("Instrument with symbol '" + request.symbol() + "' not found"));

        // Only delivery trades move the holding: an intraday position is squared off the
        // same day and never changes what the client actually owns at end of day, so it
        // never needs the "enough held" check either.
        if (request.tradeType() == TradeType.DELIVERY) {
            applyToHolding(user, instrument, request.side(), request.quantity(), request.price());
        }

        Trade trade = new Trade();
        trade.setUser(user);
        trade.setInstrument(instrument);
        trade.setSide(request.side());
        trade.setQuantity(request.quantity());
        trade.setPrice(request.price());
        trade.setTradeType(request.tradeType());
        trade.setTradeDate(LocalDate.now());
        trade.setStatus(TradeStatus.PENDING);

        Trade saved = tradeRepository.save(trade);
        return tradeMapper.toResponse(saved);
    }

    private void applyToHolding(User user, Instrument instrument, Side side, int quantity, BigDecimal price) {
        Holding holding = holdingRepository
                .findByUserIdAndInstrumentIdForUpdate(user.getId(), instrument.getId())
                .orElse(null);

        if (side == Side.BUY) {
            if (holding == null) {
                holding = new Holding();
                holding.setUser(user);
                holding.setInstrument(instrument);
                holding.setQuantity(quantity);
                holding.setAverageBuyPrice(price.setScale(MONEY_SCALE, RoundingMode.HALF_UP));
            } else {
                BigDecimal existingCost = holding.getAverageBuyPrice().multiply(BigDecimal.valueOf(holding.getQuantity()));
                BigDecimal newCost = price.multiply(BigDecimal.valueOf(quantity));
                int newQuantity = holding.getQuantity() + quantity;
                BigDecimal newAveragePrice = existingCost.add(newCost)
                        .divide(BigDecimal.valueOf(newQuantity), MONEY_SCALE, RoundingMode.HALF_UP);
                holding.setQuantity(newQuantity);
                holding.setAverageBuyPrice(newAveragePrice);
            }
            holdingRepository.save(holding);
            return;
        }

        // SELL: average buy price of the remaining shares is unaffected by a partial sale,
        // only the quantity changes.
        int heldQuantity = holding == null ? 0 : holding.getQuantity();
        if (heldQuantity < quantity) {
            throw new InsufficientHoldingException(
                    "Cannot sell " + quantity + " of " + instrument.getSymbol() + "; only " + heldQuantity + " held");
        }
        int remainingQuantity = heldQuantity - quantity;
        if (remainingQuantity == 0) {
            holdingRepository.delete(holding);
        } else {
            holding.setQuantity(remainingQuantity);
            holdingRepository.save(holding);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TradeResponse> listTrades(Long userId, LocalDate tradeDate, String symbol, TradeStatus status,
                                           Pageable pageable) {
        Specification<Trade> spec = Specification.where(TradeSpecifications.belongsToUser(userId));
        if (tradeDate != null) {
            spec = spec.and(TradeSpecifications.hasTradeDate(tradeDate));
        }
        if (symbol != null && !symbol.isBlank()) {
            spec = spec.and(TradeSpecifications.hasSymbol(symbol));
        }
        if (status != null) {
            spec = spec.and(TradeSpecifications.hasStatus(status));
        }
        return tradeRepository.findAll(spec, pageable).map(tradeMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public TradeResponse getTradeById(Long userId, Long tradeId) {
        Trade trade = tradeRepository.findByIdAndUser_Id(tradeId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Trade with id " + tradeId + " not found"));
        return tradeMapper.toResponse(trade);
    }
}
