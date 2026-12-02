package com.tradesettle.security;

import com.tradesettle.entity.User;

public interface JwtService {

    IssuedToken createToken(User user);

    JwtClaims parseToken(String token);
}
