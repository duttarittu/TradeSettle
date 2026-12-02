package com.tradesettle.dto;

import java.time.Instant;

import com.tradesettle.entity.Role;

public record AuthResponse(String token, Instant expiresAt, Role role) {
}
