package com.roastrush.auth.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.exception.AuthErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window IP rate limiter protecting authentication & OTP endpoints against brute-force attacks.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> RATE_LIMITED_PATHS = Set.of(
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/forgot-password"
    );

    private final int maxAttempts;
    private final int windowSeconds;
    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Deque<Long>> attemptsByIp = new ConcurrentHashMap<>();

    public AuthRateLimitFilter(
            @Value("${app.auth.rate-limit.max-attempts:25}") int maxAttempts,
            @Value("${app.auth.rate-limit.window-seconds:60}") int windowSeconds,
            ObjectMapper objectMapper
    ) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.windowSeconds = Math.max(1, windowSeconds);
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path != null && RATE_LIMITED_PATHS.contains(path) && "POST".equalsIgnoreCase(request.getMethod())) {
            String key = resolveClientIp(request) + ":" + path;
            if (!tryAcquire(key)) {
                response.setStatus(429);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                objectMapper.writeValue(
                        response.getWriter(),
                        ApiResponse.error(
                                AuthErrorCode.AUTH_RATE_LIMITED.getCode(),
                                AuthErrorCode.AUTH_RATE_LIMITED.getMessage()
                        )
                );
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    public boolean tryAcquire(String key) {
        long nowMs = Instant.now().toEpochMilli();
        long cutoffMs = nowMs - (windowSeconds * 1000L);
        Deque<Long> deque = attemptsByIp.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (deque) {
            while (!deque.isEmpty() && deque.peekFirst() < cutoffMs) {
                deque.pollFirst();
            }
            if (deque.size() >= maxAttempts) {
                return false;
            }
            deque.addLast(nowMs);
            return true;
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return StringUtils.hasText(request.getRemoteAddr()) ? request.getRemoteAddr() : "unknown";
    }
}

