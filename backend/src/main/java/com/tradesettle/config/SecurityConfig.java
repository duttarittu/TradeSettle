package com.tradesettle.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.tradesettle.security.JwtAuthenticationFilter;
import com.tradesettle.security.RestAccessDeniedHandler;
import com.tradesettle.security.RestAuthenticationEntryPoint;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Stateless (no session, no JSESSIONID), CSRF disabled, and locked down by
    // rule per area. CSRF protection exists to stop a browser automatically
    // attaching a victim's SESSION COOKIE to a forged cross-site request; this
    // API has no session cookie to forge in the first place - every request
    // must carry its own JWT in the Authorization header, which a third-party
    // site cannot read or attach on the victim's behalf. Without cookie-based
    // auth, CSRF has nothing to exploit, so disabling it here isn't a
    // shortcut, it's the correct configuration for a stateless bearer-token API.
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter,
                                            RestAuthenticationEntryPoint authenticationEntryPoint,
                                            RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/api/auth/**",
                                "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**")
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/instruments/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/instruments/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/instruments/**").hasRole("ADMIN")
                        .requestMatchers("/api/settlement/**").hasRole("ADMIN")
                        .requestMatchers("/api/dev/**").hasRole("ADMIN")
                        .requestMatchers("/api/trades/**", "/api/portfolio/**", "/api/contract-notes/**").authenticated()
                        // Everything else (including an unmapped URL) is left alone here,
                        // so it still resolves to NoResourceFoundException -> 404 instead
                        // of being turned into a 401/403 before the dispatcher even runs.
                        // /api/charges/** isn't covered by any rule above either, since it
                        // wasn't part of the access rules asked for this step.
                        .anyRequest().permitAll())
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
