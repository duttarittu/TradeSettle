package com.tradesettle.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import com.tradesettle.security.JwtAuthenticationFilter;
import com.tradesettle.security.JwtServiceImpl;
import com.tradesettle.security.RestAccessDeniedHandler;
import com.tradesettle.security.RestAuthenticationEntryPoint;

// @WebMvcTest only retains web-layer-relevant beans (controllers named in the
// slice, filters, converters, @ControllerAdvice...), not plain @Service/
// @Component business beans or @ConfigurationProperties bindings - so
// importing SecurityConfig alone leaves its filterChain() bean unable to
// resolve JwtAuthenticationFilter's own dependency chain (JwtService, which
// in turn needs JwtProperties). This bundles everything that chain actually
// needs into one importable unit, with a hand-built JwtProperties since
// nothing in a @WebMvcTest slice binds @ConfigurationProperties for us.
@TestConfiguration
@Import({SecurityConfig.class, JwtServiceImpl.class, JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
public class SecurityTestConfig {

    @Bean
    public JwtProperties jwtProperties() {
        return new JwtProperties("test-only-jwt-signing-secret-at-least-32-bytes-long", 60);
    }
}
