package com.roastrush.auth.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.exception.AuthErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Set<String> PUBLIC_AUTH_PATHS = Set.of(
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/api/v1/auth/refresh",
            "/api/v1/auth/forgot-password",
            "/api/v1/auth/reset-password"
    );

    private final JwtTokenProvider jwtTokenProvider;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (path != null && PUBLIC_AUTH_PATHS.contains(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String bearerToken = request.getHeader("Authorization");
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            String token = bearerToken.substring(7);
            if (jwtTokenProvider.validateToken(token)) {
                String email = jwtTokenProvider.getEmailFromToken(token);
                Integer tokenVersion = jwtTokenProvider.getTokenVersionFromToken(token);
                Optional<UserEntity> userOpt = email != null
                        ? userRepository.findByEmailIgnoreCase(email)
                        : Optional.empty();

                if (userOpt.isEmpty()
                        || userOpt.get().getStatus() != AccountStatus.ACTIVE
                        || tokenVersion == null
                        || userOpt.get().getTokenVersion() != tokenVersion) {
                    writeUnauthorized(response);
                    return;
                }

                UserEntity user = userOpt.get();
                var authority = new SimpleGrantedAuthority("ROLE_" + user.getRole().name());
                var authentication = new UsernamePasswordAuthenticationToken(
                        user.getEmail(), null, List.of(authority)
                );
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                writeUnauthorized(response);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(
                response.getWriter(),
                ApiResponse.error(
                        AuthErrorCode.AUTH_UNAUTHORIZED.getCode(),
                        AuthErrorCode.AUTH_UNAUTHORIZED.getMessage()
                )
        );
    }
}
