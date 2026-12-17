package com.roastrush.auth.application.service;

import com.roastrush.auth.application.dto.*;
import com.roastrush.auth.domain.entity.PasswordResetOtpEntity;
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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthApplicationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetOtpRepository passwordResetOtpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final EmailNotificationService emailNotificationService;

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    @Value("${app.jwt.refresh-remember-expiration-ms:2592000000}")
    private long refreshRememberExpirationMs;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        return register(request, null, null);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request, String userAgent, String ipAddress) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new AppException(AuthErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }

        String address = StringUtils.hasText(request.getDefaultAddress())
                ? request.getDefaultAddress().trim()
                : "";

        UserEntity entity = UserEntity.builder()
                .id("usr-" + UUID.randomUUID().toString().substring(0, 8))
                .fullName(request.getFullName().trim())
                .email(normalizedEmail)
                .phone(request.getPhone().trim())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .defaultAddress(address)
                .role(UserRole.CUSTOMER)
                .memberTier(MemberTier.MEMBER)
                .status(AccountStatus.ACTIVE)
                .ordersCount(0)
                .totalSpent(0L)
                .tokenVersion(0)
                .build();

        UserEntity saved = userRepository.save(entity);
        return issueTokenPair(saved, true, userAgent, ipAddress);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        return login(request, null, null);
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String userAgent, String ipAddress) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new AppException(AuthErrorCode.AUTH_INVALID_CREDENTIALS);
        }

        if (user.getStatus() == AccountStatus.LOCKED) {
            throw new AppException(AuthErrorCode.AUTH_ACCOUNT_LOCKED);
        }

        return issueTokenPair(user, request.isRememberMe(), userAgent, ipAddress);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request) {
        return refresh(request, null, null);
    }

    @Transactional
    public AuthResponse refresh(RefreshTokenRequest request, String userAgent, String ipAddress) {
        String hash = sha256(request.getRefreshToken().trim());
        RefreshTokenEntity stored = refreshTokenRepository.findByTokenHash(hash)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_REFRESH_TOKEN_INVALID));

        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now())) {
            throw new AppException(AuthErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }

        UserEntity user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));

        if (user.getStatus() == AccountStatus.LOCKED) {
            refreshTokenRepository.revokeAllActiveByUserId(user.getId());
            throw new AppException(AuthErrorCode.AUTH_ACCOUNT_LOCKED);
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);
        return issueTokenPair(user, stored.isRememberMe(), userAgent, ipAddress);
    }

    @Transactional(readOnly = true)
    public List<UserSessionDto> listActiveSessions(String email) {
        return listActiveSessions(email, null);
    }

    @Transactional(readOnly = true)
    public List<UserSessionDto> listActiveSessions(String email, String rawCurrentRefreshToken) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));
        String currentHash = StringUtils.hasText(rawCurrentRefreshToken) ? sha256(rawCurrentRefreshToken.trim()) : null;
        return refreshTokenRepository
                .findByUserIdAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(user.getId(), Instant.now())
                .stream()
                .map(rt -> UserSessionDto.from(rt, currentHash))
                .toList();
    }

    @Transactional
    public void revokeSession(String email, String sessionId) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));
        RefreshTokenEntity session = refreshTokenRepository.findByIdAndUserId(sessionId, user.getId())
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_REFRESH_TOKEN_INVALID,
                        "Không tìm thấy phiên đăng nhập cần thu hồi."));
        session.setRevoked(true);
        refreshTokenRepository.save(session);
    }

    @Transactional
    public int revokeOtherSessions(String email, String rawCurrentRefreshToken) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));
        String currentHash = StringUtils.hasText(rawCurrentRefreshToken) ? sha256(rawCurrentRefreshToken.trim()) : null;
        List<RefreshTokenEntity> active = refreshTokenRepository
                .findByUserIdAndRevokedFalseAndExpiresAtAfterOrderByCreatedAtDesc(user.getId(), Instant.now());
        int count = 0;
        for (RefreshTokenEntity rt : active) {
            if (currentHash == null || !currentHash.equals(rt.getTokenHash())) {
                rt.setRevoked(true);
                refreshTokenRepository.save(rt);
                count++;
            }
        }
        return count;
    }

    @Transactional
    public void logout(String email, String rawRefreshToken) {
        if (StringUtils.hasText(rawRefreshToken)) {
            refreshTokenRepository.findByTokenHash(sha256(rawRefreshToken.trim()))
                    .ifPresent(rt -> {
                        rt.setRevoked(true);
                        refreshTokenRepository.save(rt);
                    });
        }
        if (StringUtils.hasText(email)) {
            userRepository.findByEmailIgnoreCase(email.trim()).ifPresent(user -> {
                user.setTokenVersion(user.getTokenVersion() + 1);
                userRepository.save(user);
                refreshTokenRepository.revokeAllActiveByUserId(user.getId());
            });
        }
    }

    @Transactional(readOnly = true)
    public UserProfileDto getCurrentUserProfile(String email) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));
        return UserProfileDto.from(user);
    }

    @Transactional
    public UserProfileDto updateProfile(String email, UpdateProfileRequest request) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));

        user.setFullName(request.getFullName().trim());
        user.setPhone(request.getPhone().trim());
        user.setDefaultAddress(request.getDefaultAddress().trim());

        UserEntity saved = userRepository.save(user);
        return UserProfileDto.from(saved);
    }

    @Transactional
    public void changePassword(String email, ChangePasswordRequest request) {
        UserEntity user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new AppException(AuthErrorCode.AUTH_PASSWORD_MISMATCH);
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new AppException(AuthErrorCode.AUTH_PASSWORD_SAME_AS_OLD);
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId());
    }

    @Transactional
    public String forgotPassword(ForgotPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        var userOpt = userRepository.findByEmailIgnoreCase(normalizedEmail);
        if (userOpt.isEmpty()) {
            return null;
        }
        UserEntity user = userOpt.get();
        String otp = String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
        passwordResetOtpRepository.save(PasswordResetOtpEntity.builder()
                .id("otp-" + UUID.randomUUID().toString().substring(0, 8))
                .email(normalizedEmail)
                .otpHash(sha256(otp))
                .expiresAt(Instant.now().plus(10, ChronoUnit.MINUTES))
                .used(false)
                .build());
        emailNotificationService.sendPasswordResetOtpEmail(user.getEmail(), user.getFullName(), otp);
        return otp;
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        PasswordResetOtpEntity otpEntity = passwordResetOtpRepository
                .findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(normalizedEmail)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_RESET_OTP_INVALID));

        if (otpEntity.getExpiresAt().isBefore(Instant.now())
                || !otpEntity.getOtpHash().equals(sha256(request.getOtp().trim()))) {
            throw new AppException(AuthErrorCode.AUTH_RESET_OTP_INVALID);
        }

        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId());

        otpEntity.setUsed(true);
        passwordResetOtpRepository.save(otpEntity);
    }

    private AuthResponse issueTokenPair(UserEntity user, boolean rememberMe, String userAgent, String ipAddress) {
        String accessToken = jwtTokenProvider.generateToken(user);
        String rawRefreshToken = "rr-rt-" + UUID.randomUUID() + "-" + UUID.randomUUID().toString().substring(0, 8);
        long ttlMs = rememberMe ? refreshRememberExpirationMs : refreshExpirationMs;
        String safeAgent = StringUtils.hasText(userAgent)
                ? userAgent.substring(0, Math.min(280, userAgent.length()))
                : null;
        String safeIp = StringUtils.hasText(ipAddress)
                ? ipAddress.substring(0, Math.min(60, ipAddress.length()))
                : null;

        refreshTokenRepository.save(RefreshTokenEntity.builder()
                .id("rt-" + UUID.randomUUID().toString().substring(0, 8))
                .userId(user.getId())
                .tokenHash(sha256(rawRefreshToken))
                .expiresAt(Instant.now().plusMillis(ttlMs))
                .revoked(false)
                .rememberMe(rememberMe)
                .userAgent(safeAgent)
                .ipAddress(safeIp)
                .build());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(rawRefreshToken)
                .tokenType("Bearer")
                .expiresInSeconds(jwtTokenProvider.getExpirationSeconds())
                .user(UserProfileDto.from(user))
                .build();
    }

    static String sha256(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
