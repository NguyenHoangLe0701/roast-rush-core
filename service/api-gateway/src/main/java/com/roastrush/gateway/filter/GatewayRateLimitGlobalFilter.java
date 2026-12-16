package com.roastrush.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Distributed token-bucket / fixed-window rate limiter protecting Flash Sale, reservation,
 * and authentication endpoints at the Gateway edge (Redis-backed when enabled, local fallback otherwise).
 */
@Slf4j
@Component
public class GatewayRateLimitGlobalFilter implements GlobalFilter, Ordered {

    private record WindowCounter(long windowEpochSec, AtomicInteger count) {}

    private final ObjectProvider<ReactiveStringRedisTemplate> redisTemplateProvider;
    private final Map<String, WindowCounter> localCounters = new ConcurrentHashMap<>();

    @Value("${app.gateway.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${app.gateway.rate-limit.redis-enabled:false}")
    private boolean redisEnabled;

    public GatewayRateLimitGlobalFilter(ObjectProvider<ReactiveStringRedisTemplate> redisTemplateProvider) {
        this.redisTemplateProvider = redisTemplateProvider;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (!enabled || HttpMethod.OPTIONS.equals(exchange.getRequest().getMethod())) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getURI().getPath();
        Rule rule = matchRule(path, exchange.getRequest().getMethod());
        if (rule == null) {
            return chain.filter(exchange);
        }

        String clientIp = resolveClientIp(exchange);
        String key = "rl:" + rule.bucketName + ":" + clientIp;

        if (redisEnabled) {
            ReactiveStringRedisTemplate redis = redisTemplateProvider.getIfAvailable();
            if (redis != null) {
                return checkRedisLimit(redis, key, rule)
                        .onErrorResume(ex -> {
                            log.debug("Redis rate-limit fallback for {}: {}", key, ex.getMessage());
                            return Mono.just(checkLocalLimit(key, rule));
                        })
                        .flatMap(allowed -> allowed
                                ? chain.filter(exchange)
                                : writeRateLimitedResponse(exchange, rule.windowSeconds));
            }
        }

        if (!checkLocalLimit(key, rule)) {
            return writeRateLimitedResponse(exchange, rule.windowSeconds);
        }
        return chain.filter(exchange);
    }

    private Mono<Boolean> checkRedisLimit(ReactiveStringRedisTemplate redis, String key, Rule rule) {
        return redis.opsForValue().increment(key)
                .flatMap(count -> {
                    if (count == 1L) {
                        return redis.expire(key, Duration.ofSeconds(rule.windowSeconds))
                                .thenReturn(true);
                    }
                    return Mono.just(count <= rule.maxRequests);
                });
    }

    private boolean checkLocalLimit(String key, Rule rule) {
        long currentWindow = System.currentTimeMillis() / 1000L / rule.windowSeconds;
        WindowCounter counter = localCounters.compute(key, (k, existing) -> {
            if (existing == null || existing.windowEpochSec != currentWindow) {
                return new WindowCounter(currentWindow, new AtomicInteger(0));
            }
            return existing;
        });
        return counter.count.incrementAndGet() <= rule.maxRequests;
    }

    private Mono<Void> writeRateLimitedResponse(ServerWebExchange exchange, int retryAfterSec) {
        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().set("Retry-After", String.valueOf(retryAfterSec));
        byte[] bytes = ("{\"success\":false,\"errorCode\":\"GATEWAY_RATE_LIMITED\","
                + "\"message\":\"Bạn thao tác quá nhanh. Vui lòng thử lại sau ít giây.\"}")
                .getBytes(StandardCharsets.UTF_8);
        return exchange.getResponse().writeWith(
                Mono.just(exchange.getResponse().bufferFactory().wrap(bytes))
        );
    }

    private Rule matchRule(String path, HttpMethod method) {
        if (HttpMethod.POST.equals(method) && path.startsWith("/api/v1/flash-sales/reserve")) {
            return new Rule("flashsale", 20, 60);
        }
        if (HttpMethod.POST.equals(method) && path.startsWith("/api/v1/orders/reserve")) {
            return new Rule("order_reserve", 20, 60);
        }
        if (HttpMethod.POST.equals(method)
                && (path.equals("/api/v1/auth/login")
                || path.equals("/api/v1/auth/register")
                || path.equals("/api/v1/auth/forgot-password"))) {
            return new Rule("auth_sensitive", 30, 60);
        }
        return null;
    }

    private String resolveClientIp(ServerWebExchange exchange) {
        String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        if (exchange.getRequest().getRemoteAddress() != null
                && exchange.getRequest().getRemoteAddress().getAddress() != null) {
            return exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        }
        return "unknown";
    }

    @Override
    public int getOrder() {
        return -100;
    }

    private record Rule(String bucketName, int maxRequests, int windowSeconds) {}
}

