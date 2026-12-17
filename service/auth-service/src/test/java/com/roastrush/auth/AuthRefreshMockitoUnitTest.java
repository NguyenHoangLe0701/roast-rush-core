package com.roastrush.auth;

import com.roastrush.auth.application.dto.AuthResponse;
import com.roastrush.auth.application.dto.RefreshTokenRequest;
import com.roastrush.auth.application.service.AuthApplicationService;
import com.roastrush.auth.application.service.EmailNotificationService;
import com.roastrush.auth.domain.entity.RefreshTokenEntity;
import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.domain.model.UserRole;
import com.roastrush.auth.domain.repository.PasswordResetOtpRepository;
import com.roastrush.auth.domain.repository.RefreshTokenRepository;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.auth.infrastructure.security.JwtTokenProvider;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.exception.AuthErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthRefreshMockitoUnitTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private PasswordResetOtpRepository passwordResetOtpRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private EmailNotificationService emailNotificationService;

    @InjectMocks
    private AuthApplicationService service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "refreshExpirationMs", 604_800_000L);
        ReflectionTestUtils.setField(service, "refreshRememberExpirationMs", 2_592_000_000L);
    }

    @Test
    @DisplayName("[AUTH-020] Rotating refresh token revokes old token so second concurrent/replay call fails with AUTH_REFRESH_TOKEN_INVALID")
    void refresh_secondCallWithRotatedToken_throwsRefreshTokenInvalid() {
        UserEntity user = UserEntity.builder()
                .id("usr-1")
                .email("qa@roastrush.io")
                .fullName("QA User")
                .role(UserRole.CUSTOMER)
                .status(AccountStatus.ACTIVE)
                .memberTier(MemberTier.MEMBER)
                .tokenVersion(0)
                .build();
        RefreshTokenEntity stored = RefreshTokenEntity.builder()
                .id("rt-1")
                .userId("usr-1")
                .tokenHash("ignored")
                .revoked(false)
                .rememberMe(false)
                .expiresAt(Instant.now().plus(1, ChronoUnit.DAYS))
                .build();

        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(stored));
        when(userRepository.findById("usr-1")).thenReturn(Optional.of(user));
        when(refreshTokenRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(jwtTokenProvider.generateToken(any(UserEntity.class)))
                .thenReturn("new-jwt-access");
        when(jwtTokenProvider.getExpirationSeconds()).thenReturn(900L);

        RefreshTokenRequest req = new RefreshTokenRequest();
        req.setRefreshToken("rr-rt-concurrent-1");

        // Tab 1 succeeds and revokes stored token
        AuthResponse first = service.refresh(req, "Chrome", "127.0.0.1");
        assertThat(first.getAccessToken()).isEqualTo("new-jwt-access");
        assertThat(stored.isRevoked()).isTrue();

        // Tab 2 replaying the same refresh token must be rejected cleanly (401, not 500)
        assertThatThrownBy(() -> service.refresh(req, "Chrome", "127.0.0.1"))
                .isInstanceOf(AppException.class)
                .satisfies(ex -> assertThat(((AppException) ex).getErrorCode()).isEqualTo(AuthErrorCode.AUTH_REFRESH_TOKEN_INVALID));
    }
}
