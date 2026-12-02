package com.tradesettle.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

// Fires whenever an unauthenticated request is denied: no Authorization header
// at all (Spring Security's own default message), or JwtAuthenticationFilter
// rejecting a present-but-invalid/expired token (its own, more specific
// message) - authException.getMessage() carries whichever applies.
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                          AuthenticationException authException) throws IOException {
        SecurityErrorResponseWriter.write(request, response, objectMapper, HttpStatus.UNAUTHORIZED,
                authException.getMessage());
    }
}
