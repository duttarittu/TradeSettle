package com.tradesettle.service;

import com.tradesettle.dto.AuthResponse;
import com.tradesettle.dto.LoginRequest;
import com.tradesettle.dto.RegisterRequest;

public interface AuthService {

    AuthResponse register(RegisterRequest request);

    AuthResponse login(LoginRequest request);
}
