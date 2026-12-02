package com.tradesettle.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tradesettle.cache")
public record CacheProperties(String keyPrefix, long ttlMinutes) {
}
