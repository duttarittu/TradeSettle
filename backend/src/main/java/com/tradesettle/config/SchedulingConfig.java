package com.tradesettle.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@EnableScheduling
public class SchedulingConfig {

    // A dedicated, named pool for @Scheduled methods ("scheduler-N" threads),
    // entirely separate from settlementExecutor's "settle-worker-N" pool.
    // Without this bean, Spring Boot would still auto-configure its own
    // single-thread default TaskScheduler - already a different pool from
    // settlementExecutor - but naming and sizing it explicitly here makes
    // that separation visible in a thread dump instead of implicit.
    @Bean
    public TaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("scheduler-");
        return scheduler;
    }
}
