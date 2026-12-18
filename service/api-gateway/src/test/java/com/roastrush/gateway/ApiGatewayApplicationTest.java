package com.roastrush.gateway;

import com.roastrush.gateway.filter.JwtGatewayGlobalFilter;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class ApiGatewayApplicationTest {

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private JwtGatewayGlobalFilter jwtGatewayGlobalFilter;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    @DisplayName("API Gateway loads all 4 microservice routes (auth, product, order, payment)")
    void gatewayRoutesLoaded_containsAllMicroservices() {
        List<String> routeIds = routeLocator.getRoutes()
                .map(Route::getId)
                .collectList()
                .block();

        assertThat(routeIds).containsExactlyInAnyOrder(
                "auth-service-route",
                "product-service-route",
                "order-service-route",
                "payment-service-route"
        );
    }

    @Test
    @DisplayName("Gateway blocks /internal/** (403), unauthenticated /admin/** (401), CUSTOMER /admin/** (403), and strips spoofed headers")
    void gatewayRbacAndHeaderSanitization_enforced() {
        GatewayFilterChain noopChain = exchange -> Mono.empty();

        // 1. /internal/** blocked externally
        MockServerWebExchange internalEx = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/internal/orders/RR-1/mark-paid").build()
        );
        jwtGatewayGlobalFilter.filter(internalEx, noopChain).block();
        assertThat(internalEx.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 2. Unauthenticated /admin/** with spoofed header -> 401
        MockServerWebExchange unauthAdminEx = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/admin/orders")
                        .header("X-User-Role", "ADMIN")
                        .build()
        );
        jwtGatewayGlobalFilter.filter(unauthAdminEx, noopChain).block();
        assertThat(unauthAdminEx.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        // 3. CUSTOMER JWT -> 403 on /admin/**
        String customerJwt = buildToken("cus-01", "minhquan@roastrush.vn", "CUSTOMER");
        MockServerWebExchange customerAdminEx = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/admin/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerJwt)
                        .build()
        );
        jwtGatewayGlobalFilter.filter(customerAdminEx, noopChain).block();
        assertThat(customerAdminEx.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        // 4. ADMIN JWT -> forwarded with verified X-User-* headers
        String adminJwt = buildToken("usr-admin-01", "admin@roastrush.vn", "ADMIN");
        MockServerWebExchange adminEx = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/admin/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt)
                        .header("X-Internal-Secret", "spoofed")
                        .build()
        );
        AtomicReference<HttpHeaders> forwardedHeaders = new AtomicReference<>();
        jwtGatewayGlobalFilter.filter(adminEx, ex -> {
            forwardedHeaders.set(ex.getRequest().getHeaders());
            return Mono.empty();
        }).block();

        assertThat(forwardedHeaders.get().getFirst("X-User-Id")).isEqualTo("usr-admin-01");
        assertThat(forwardedHeaders.get().getFirst("X-User-Role")).isEqualTo("ADMIN");
        assertThat(forwardedHeaders.get().getFirst("X-Internal-Secret")).isNull();
    }

    @Test
    @DisplayName("Gateway blocks unauthenticated /flash-sales/reserve & /release (401) and forwards authenticated CUSTOMER JWT")
    void gatewayFlashSaleReserveAndRelease_requireJwt() {
        GatewayFilterChain noopChain = exchange -> Mono.empty();

        MockServerWebExchange unauthReserve = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/flash-sales/reserve").build()
        );
        jwtGatewayGlobalFilter.filter(unauthReserve, noopChain).block();
        assertThat(unauthReserve.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        MockServerWebExchange unauthRelease = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/flash-sales/release").build()
        );
        jwtGatewayGlobalFilter.filter(unauthRelease, noopChain).block();
        assertThat(unauthRelease.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);

        String customerJwt = buildToken("cus-01", "minhquan@roastrush.vn", "CUSTOMER");
        MockServerWebExchange authReserve = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/flash-sales/reserve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + customerJwt)
                        .build()
        );
        AtomicReference<HttpHeaders> forwarded = new AtomicReference<>();
        jwtGatewayGlobalFilter.filter(authReserve, ex -> {
            forwarded.set(ex.getRequest().getHeaders());
            return Mono.empty();
        }).block();

        assertThat(forwarded.get().getFirst("X-User-Id")).isEqualTo("cus-01");
        assertThat(forwarded.get().getFirst("X-User-Role")).isEqualTo("CUSTOMER");
    }

    private String buildToken(String userId, String email, String role) {
        return Jwts.builder()
                .subject(userId)
                .claim("email", email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}

