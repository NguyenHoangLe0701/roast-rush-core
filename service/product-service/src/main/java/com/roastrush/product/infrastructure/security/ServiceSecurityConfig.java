package com.roastrush.product.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.common.security.InternalServiceAuthFilter;
import com.roastrush.common.security.JsonSecurityHandlers;
import com.roastrush.common.security.RoleHeaderAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class ServiceSecurityConfig {

    private final ObjectMapper objectMapper;

    @Value("${app.internal.secret:roastrush-local-internal-dev}")
    private String internalSecret;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(JsonSecurityHandlers.unauthorizedEntryPoint(objectMapper))
                        .accessDeniedHandler(JsonSecurityHandlers.forbiddenHandler(objectMapper))
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/flash-sales/reserve", "/api/v1/flash-sales/release").authenticated()
                        .anyRequest().permitAll()
                )
                .addFilterBefore(new InternalServiceAuthFilter(internalSecret, objectMapper), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new RoleHeaderAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}

