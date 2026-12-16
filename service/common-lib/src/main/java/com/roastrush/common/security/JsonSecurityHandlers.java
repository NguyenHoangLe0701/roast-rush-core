package com.roastrush.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.roastrush.common.dto.ApiResponse;
import com.roastrush.common.exception.AuthErrorCode;
import com.roastrush.common.exception.CommonErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/**
 * Shared JSON error handlers for 401 Unauthorized and 403 Forbidden across microservices.
 */
public final class JsonSecurityHandlers {

    private JsonSecurityHandlers() {
    }

    public static AuthenticationEntryPoint unauthorizedEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) -> writeJsonError(
                response,
                objectMapper,
                HttpServletResponse.SC_UNAUTHORIZED,
                AuthErrorCode.AUTH_UNAUTHORIZED.getCode(),
                AuthErrorCode.AUTH_UNAUTHORIZED.getMessage()
        );
    }

    public static AccessDeniedHandler forbiddenHandler(ObjectMapper objectMapper) {
        return (request, response, accessDeniedException) -> writeJsonError(
                response,
                objectMapper,
                HttpServletResponse.SC_FORBIDDEN,
                CommonErrorCode.FORBIDDEN.getCode(),
                "Bạn không có quyền quản trị để thực hiện thao tác này."
        );
    }

    private static void writeJsonError(
            HttpServletResponse response,
            ObjectMapper objectMapper,
            int status,
            String code,
            String message
    ) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(code, message));
    }
}

