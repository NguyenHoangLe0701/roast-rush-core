package com.roastrush.auth.interfaces.rest;

import com.roastrush.auth.application.dto.*;
import com.roastrush.auth.application.service.AuthApplicationService;
import com.roastrush.common.dto.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthApplicationService authApplicationService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthResponse response = authApplicationService.register(
                request,
                servletRequest.getHeader("User-Agent"),
                extractClientIp(servletRequest)
        );
        return ResponseEntity.ok(ApiResponse.ok("Đăng ký tài khoản thành công.", response));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthResponse response = authApplicationService.login(
                request,
                servletRequest.getHeader("User-Agent"),
                extractClientIp(servletRequest)
        );
        return ResponseEntity.ok(ApiResponse.ok("Đăng nhập thành công.", response));
    }

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthResponse>> refresh(
            @Valid @RequestBody RefreshTokenRequest request,
            HttpServletRequest servletRequest
    ) {
        AuthResponse response = authApplicationService.refresh(
                request,
                servletRequest.getHeader("User-Agent"),
                extractClientIp(servletRequest)
        );
        return ResponseEntity.ok(ApiResponse.ok("Làm mới phiên đăng nhập thành công.", response));
    }

    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(
            Authentication authentication,
            @RequestBody(required = false) LogoutRequest request
    ) {
        String email = authentication != null ? authentication.getName() : null;
        String refreshToken = request != null ? request.getRefreshToken() : null;
        authApplicationService.logout(email, refreshToken);
        return ResponseEntity.ok(ApiResponse.ok("Đăng xuất thành công.", null));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authApplicationService.forgotPassword(request);
        return ResponseEntity.ok(ApiResponse.ok(
                "Nếu email tồn tại trong hệ thống, mã xác thực OTP đã được tạo (hiệu lực 10 phút).",
                null
        ));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authApplicationService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.ok("Đặt lại mật khẩu thành công. Vui lòng đăng nhập lại.", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserProfileDto>> me(Authentication authentication) {
        UserProfileDto profile = authApplicationService.getCurrentUserProfile(authentication.getName());
        return ResponseEntity.ok(ApiResponse.ok(profile));
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}

