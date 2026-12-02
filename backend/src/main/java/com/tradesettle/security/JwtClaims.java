package com.tradesettle.security;

import com.tradesettle.entity.Role;

public record JwtClaims(Long userId, String email, Role role) {
}
