package com.roastrush.auth.application.service;

import com.roastrush.auth.application.dto.AuthResponse;
import com.roastrush.auth.application.dto.LoginRequest;
import com.roastrush.auth.application.dto.RegisterRequest;
import com.roastrush.auth.application.dto.UpdateProfileRequest;
import com.roastrush.auth.application.dto.UserProfileDto;
import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.domain.model.UserRole;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.auth.infrastructure.security.JwtTokenProvider;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.exception.AuthErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthApplicationService {

    private static final String DEFAULT_VN_ADDRESS = "68 Nguyễn Huệ, P. Bến Nghé, Quận 1, TP. Hồ Chí Minh";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new AppException(AuthErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }

        String address = StringUtils.hasText(request.getDefaultAddress())
                ? request.getDefaultAddress().trim()
                : DEFAULT_VN_ADDRESS;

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
                .build();

        UserEntity saved = userRepository.save(entity);
        String token = jwtTokenProvider.generateToken(saved);

        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .user(UserProfileDto.from(saved))
                .build();
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        UserEntity user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_INVALID_CREDENTIALS));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new AppException(AuthErrorCode.AUTH_INVALID_CREDENTIALS);
        }

        if (user.getStatus() == AccountStatus.LOCKED) {
            throw new AppException(AuthErrorCode.AUTH_ACCOUNT_LOCKED);
        }

        String token = jwtTokenProvider.generateToken(user);
        return AuthResponse.builder()
                .accessToken(token)
                .tokenType("Bearer")
                .user(UserProfileDto.from(user))
                .build();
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
}

