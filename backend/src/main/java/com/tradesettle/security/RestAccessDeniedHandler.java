package com.tradesettle.security;

import java.io.IOException;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.ObjectMapper;

// Fires when a correctly authenticated user is denied by an authorization rule,
// e.g. a CLIENT calling an ADMIN-only endpoint - a 403, not a 401, since who
// they are isn't in question, only what they're allowed to do.
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                        AccessDeniedException accessDeniedException) throws IOException {
        SecurityErrorResponseWriter.write(request, response, objectMapper, HttpStatus.FORBIDDEN,
                "You do not have permission to access this resource");
    }
}
