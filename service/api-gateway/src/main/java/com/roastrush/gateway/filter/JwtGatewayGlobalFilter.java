package com.roastrush.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/**
 * Validates incoming Bearer JWT tokens at the Gateway edge and forwards
 * X-User-Id, X-User-Email, and X-User-Role headers to downstream microservices.
 */
@Slf4j
@Component
public class JwtGatewayGlobalFilter implements GlobalFilter, Ordered {

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.gateway.enforce-admin-rbac:true}")
    private boolean enforceAdminRbac;

    private SecretKey signingKey;

    @PostConstruct
    void init() {
        this.signingKey = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (path.startsWith("/api/v1/internal/")) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        String userId = null;
        String email = null;
        String role = null;

        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            try {
                Claims claims = Jwts.parser()
                        .verifyWith(signingKey)
                        .build()
                        .parseSignedClaims(token)
                        .getPayload();
                userId = claims.getSubject();
                email = claims.get("email", String.class);
                role = claims.get("role", String.class);
            } catch (JwtException | IllegalArgumentException ex) {
                log.debug("Invalid JWT at gateway for path {}: {}", path, ex.getMessage());
            }
        }

        if (enforceAdminRbac && path.startsWith("/api/v1/admin/")) {
            if (role == null) {
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }
            if (!"ADMIN".equals(role)) {
                exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
                return exchange.getResponse().setComplete();
            }
        }

        boolean isProtectedReviewPost = HttpMethod.POST.equals(exchange.getRequest().getMethod())
                && path.startsWith("/api/v1/products/")
                && path.endsWith("/reviews");

        if (path.equals("/api/v1/auth/me")
                || path.equals("/api/v1/auth/logout")
                || path.startsWith("/api/v1/users/")
                || path.equals("/api/v1/orders/my")
                || path.equals("/api/v1/cart")
                || path.startsWith("/api/v1/cart/")
                || path.equals("/api/v1/flash-sales/reserve")
                || path.equals("/api/v1/flash-sales/release")
                || isProtectedReviewPost) {
            if (userId == null) {
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }
        }

        final String fUserId = userId;
        final String fEmail = email;
        final String fRole = role;
        ServerHttpRequest mutated = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-User-Email");
                    headers.remove("X-User-Role");
                    headers.remove("X-Internal-Secret");
                    if (fUserId != null && fEmail != null && fRole != null) {
                        headers.set("X-User-Id", fUserId);
                        headers.set("X-User-Email", fEmail);
                        headers.set("X-User-Role", fRole);
                    }
                })
                .build();
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return -10;
    }
}

