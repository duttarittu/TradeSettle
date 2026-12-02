package com.tradesettle.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tradesettle.dto.DevGenerateTradesResponse;
import com.tradesettle.entity.Instrument;
import com.tradesettle.entity.Role;
import com.tradesettle.entity.Side;
import com.tradesettle.entity.Trade;
import com.tradesettle.entity.TradeStatus;
import com.tradesettle.entity.TradeType;
import com.tradesettle.entity.User;
import com.tradesettle.repository.InstrumentRepository;
import com.tradesettle.repository.TradeRepository;
import com.tradesettle.repository.UserRepository;

@Service
@Profile("dev")
public class DevDataServiceImpl implements DevDataService {

    // Chunking bounds how many entities the persistence context holds before a
    // saveAll() flush, not a true batched INSERT: both User and Trade use
    // IDENTITY generation, which forces Hibernate to execute each insert
    // individually anyway (it needs the generated key back from every row), so
    // there is no JDBC-level batching to turn on here regardless of
    // hibernate.jdbc.batch_size.
    private static final int CHUNK_SIZE = 500;

    private final UserRepository userRepository;
    private final InstrumentRepository instrumentRepository;
    private final TradeRepository tradeRepository;

    public DevDataServiceImpl(UserRepository userRepository,
                               InstrumentRepository instrumentRepository,
                               TradeRepository tradeRepository) {
        this.userRepository = userRepository;
        this.instrumentRepository = instrumentRepository;
        this.tradeRepository = tradeRepository;
    }

    @Override
    @Transactional
    public DevGenerateTradesResponse generateTrades(int users, int tradesPerUser, LocalDate date) {
        List<Instrument> instruments = instrumentRepository.findAll();
        if (instruments.isEmpty()) {
            throw new IllegalStateException(
                    "No instruments to generate trades against; run the Flyway seed migration first");
        }

        // A short random suffix per call, not a sequential counter, so calling
        // this endpoint again for a fresh comparison run never collides with a
        // previous run's emails.
        String runId = UUID.randomUUID().toString().substring(0, 8);
        List<User> newUsers = new ArrayList<>(users);
        for (int i = 0; i < users; i++) {
            User user = new User();
            user.setName("Load Test User " + i);
            user.setEmail("loadtest-" + runId + "-" + i + "@example.com");
            user.setPasswordHash("dev-generated");
            user.setRole(Role.CLIENT);
            newUsers.add(user);
        }
        List<User> savedUsers = userRepository.saveAll(newUsers);

        int tradesCreated = 0;
        int instrumentIndex = 0;
        List<Trade> chunk = new ArrayList<>(CHUNK_SIZE);
        for (User user : savedUsers) {
            for (int j = 0; j < tradesPerUser; j++) {
                Instrument instrument = instruments.get(instrumentIndex % instruments.size());
                instrumentIndex++;

                Trade trade = new Trade();
                trade.setUser(user);
                trade.setInstrument(instrument);
                trade.setSide(j % 2 == 0 ? Side.BUY : Side.SELL);
                trade.setQuantity(10);
                trade.setPrice(instrument.getLastPrice());
                trade.setTradeType(j % 3 == 0 ? TradeType.INTRADAY : TradeType.DELIVERY);
                trade.setTradeDate(date);
                trade.setStatus(TradeStatus.PENDING);
                chunk.add(trade);
                tradesCreated++;

                if (chunk.size() == CHUNK_SIZE) {
                    tradeRepository.saveAll(chunk);
                    chunk.clear();
                }
            }
        }
        if (!chunk.isEmpty()) {
            tradeRepository.saveAll(chunk);
        }

        return new DevGenerateTradesResponse(savedUsers.size(), tradesCreated, date);
    }
}
