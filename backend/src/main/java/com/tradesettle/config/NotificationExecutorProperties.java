package com.tradesettle.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tradesettle.notifications.executor")
public record NotificationExecutorProperties(int coreSize, int maxSize, int queueCapacity) {
}
