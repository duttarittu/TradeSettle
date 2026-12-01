package com.tradesettle.config;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SettlementExecutorConfig {

    // destroyMethod = "shutdown" (not shutdownNow) lets any settlement task
    // already running finish normally when the app stops; it just stops
    // accepting new tasks. Spring calls this automatically when the context
    // closes, so no manual @PreDestroy wiring is needed.
    @Bean(destroyMethod = "shutdown")
    public ExecutorService settlementExecutor(@Value("${tradesettle.settlement.pool-size}") int poolSize) {
        return Executors.newFixedThreadPool(poolSize, settleWorkerThreadFactory());
    }

    // Named threads ("settle-worker-1", "settle-worker-2", ...) instead of the
    // generic "pool-1-thread-N" Executors would otherwise pick, so a thread
    // dump taken during a settlement run is actually readable.
    private ThreadFactory settleWorkerThreadFactory() {
        AtomicInteger counter = new AtomicInteger(1);
        return runnable -> new Thread(runnable, "settle-worker-" + counter.getAndIncrement());
    }
}
