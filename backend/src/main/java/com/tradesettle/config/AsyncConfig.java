package com.tradesettle.config;

import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

// proxyTargetClass = true forces CGLIB (class-based) proxying for every
// @Async bean, not just ones that implement an interface - Spring Boot
// already defaults to this globally, but it's set explicitly here so the
// choice doesn't depend on an easily-overlooked Boot default.
@Configuration
@EnableAsync(proxyTargetClass = true)
public class AsyncConfig implements AsyncConfigurer {

    private static final Logger log = LoggerFactory.getLogger(AsyncConfig.class);

    // Deliberately separate from settlementExecutor: building and logging a
    // contract note, then writing it, is unrelated, non-critical-path work.
    // Sharing settlementExecutor would mean a slow or saturated notification
    // workload could starve settlement's own per-client tasks of worker
    // threads - exactly what "must not slow down settlement" rules out.
    @Bean(name = "notificationExecutor")
    public Executor notificationExecutor(NotificationExecutorProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(properties.coreSize());
        executor.setMaxPoolSize(properties.maxSize());
        executor.setQueueCapacity(properties.queueCapacity());
        executor.setThreadNamePrefix("notify-");
        // CallerRunsPolicy would run the rejected task on whichever thread
        // called publishEvent() - here, the settlement thread itself, which
        // would then block building a contract note synchronously and defeat
        // the whole point of this pool. AbortPolicy (the JDK default) would
        // instead throw RejectedExecutionException back onto that same
        // caller. Neither fits "must not slow down settlement", so instead:
        // log it, at WARN so it's visible, and drop the task.
        executor.setRejectedExecutionHandler((task, pool) -> log.warn(
                "Notification executor saturated (active={}, queued={}); dropping a contract-note task",
                pool.getActiveCount(), pool.getQueue().size()));
        executor.initialize();
        return executor;
    }

    // @Async void methods have no Future for a caller to inspect, so an
    // exception thrown inside one has nowhere else to go. Spring's default
    // handler already logs it; this just gives control over the log format
    // instead of relying on that default silently.
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("Uncaught exception in async method '{}'", method.getName(), ex);
    }
}
