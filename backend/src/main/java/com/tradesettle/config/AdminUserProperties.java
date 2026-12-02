package com.tradesettle.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "tradesettle.security.admin")
public record AdminUserProperties(String email, String password) {
}
