package com.roastrush.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Adds defensive HTTP security headers on all API Gateway responses.
 */
@Component
public class SecurityHeadersGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        exchange.getResponse().beforeCommit(() -> {
            HttpHeaders headers = exchange.getResponse().getHeaders();
            headers.putIfAbsent("X-Content-Type-Options", java.util.List.of("nosniff"));
            headers.putIfAbsent("X-Frame-Options", java.util.List.of("DENY"));
            headers.putIfAbsent("Referrer-Policy", java.util.List.of("strict-origin-when-cross-origin"));
            headers.putIfAbsent("Permissions-Policy", java.util.List.of("camera=(), microphone=(), geolocation=()"));
            return Mono.empty();
        });
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 5;
    }
}

