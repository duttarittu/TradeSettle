package com.tradesettle.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tradesettle.security.jwt")
public record JwtProperties(String secret, long expirationMinutes) {
}
