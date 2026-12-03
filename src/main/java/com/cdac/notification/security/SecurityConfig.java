package com.cdac.notification.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.SecurityFilterChain;
import tools.jackson.databind.ObjectMapper;

/**
 * HTTP security for notification-service.
 *
 * <p>The gateway already checks the token, but every service checks it again (defence in depth,
 * design doc 11.0) and then applies role checks ({@code @PreAuthorize} on each endpoint) and
 * record-level checks in the service layer (NFR-SEC-4).
 *
 * <ul>
 *   <li>Public: {@code /}, {@code /api/health}, {@code /actuator/health/**}, {@code /error}.</li>
 *   <li>{@code /api/internal/**}: no user token; guarded by the {@code X-Api-Key} interceptor
 *       ({@code internal.InternalApiConfig}).</li>
 *   <li>Everything else: a valid access token.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper,
                                                   Converter<Jwt, AbstractAuthenticationToken> jwtConverter)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())          // stateless JSON API; browsers never call it directly
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(b -> b.disable())
                .formLogin(f -> f.disable())
                .logout(l -> l.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/api/health", "/actuator/health/**", "/error").permitAll()
                        .requestMatchers("/api/internal/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter))
                        .authenticationEntryPoint(JsonErrorHandlers.unauthorized(mapper)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(JsonErrorHandlers.unauthorized(mapper))
                        .accessDeniedHandler(JsonErrorHandlers.forbidden(mapper)));
        return http.build();
    }
}
