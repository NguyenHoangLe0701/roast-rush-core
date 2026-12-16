package com.roastrush.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.exception.CommonErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Protects internal service-to-service endpoints (/api/v1/internal/**)
 * using a shared X-Internal-Secret header.
 */
public class InternalServiceAuthFilter extends OncePerRequestFilter {

    public static final String HEADER_INTERNAL_SECRET = "X-Internal-Secret";

    private final String expectedSecret;
    private final ObjectMapper objectMapper;

    public InternalServiceAuthFilter(String expectedSecret, ObjectMapper objectMapper) {
        this.expectedSecret = expectedSecret;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path != null && path.startsWith("/api/v1/internal/")) {
            String incoming = request.getHeader(HEADER_INTERNAL_SECRET);
            boolean valid = StringUtils.hasText(expectedSecret)
                    && StringUtils.hasText(incoming)
                    && MessageDigest.isEqual(
                            expectedSecret.getBytes(StandardCharsets.UTF_8),
                            incoming.getBytes(StandardCharsets.UTF_8)
                    );
            if (!valid) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                objectMapper.writeValue(
                        response.getWriter(),
                        ApiResponse.error(
                                CommonErrorCode.FORBIDDEN.getCode(),
                                "Internal endpoint requires valid internal secret."
                        )
                );
                return;
            }
        }
        filterChain.doFilter(request, response);
    }
}

