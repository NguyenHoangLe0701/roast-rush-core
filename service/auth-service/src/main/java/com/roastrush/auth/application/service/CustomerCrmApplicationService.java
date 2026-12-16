package com.roastrush.auth.application.service;

import com.roastrush.auth.application.dto.CreateCustomerRequest;
import com.roastrush.auth.application.dto.CustomerMemberDto;
import com.roastrush.auth.application.dto.UpdateTierStatusRequest;
import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.domain.model.UserRole;
import com.roastrush.auth.domain.repository.RefreshTokenRepository;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.exception.AuthErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CustomerCrmApplicationService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<CustomerMemberDto> listCustomers() {
        return userRepository.findByRoleOrderByTotalSpentDesc(UserRole.CUSTOMER)
                .stream()
                .map(CustomerMemberDto::from)
                .toList();
    }

    @Transactional
    public CustomerMemberDto createCustomer(CreateCustomerRequest request) {
        String normalizedEmail = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new AppException(AuthErrorCode.AUTH_EMAIL_ALREADY_EXISTS);
        }

        String address = StringUtils.hasText(request.getAddress())
                ? request.getAddress().trim()
                : "TP. Hồ Chí Minh";

        UserEntity entity = UserEntity.builder()
                .id("cus-" + UUID.randomUUID().toString().substring(0, 8))
                .fullName(request.getName().trim())
                .email(normalizedEmail)
                .phone(request.getPhone().trim())
                .passwordHash(passwordEncoder.encode("12345678"))
                .defaultAddress(address)
                .role(UserRole.CUSTOMER)
                .memberTier(request.getTier() != null ? request.getTier() : MemberTier.MEMBER)
                .status(AccountStatus.ACTIVE)
                .ordersCount(0)
                .totalSpent(0L)
                .build();

        UserEntity saved = userRepository.save(entity);
        return CustomerMemberDto.from(saved);
    }

    @Transactional
    public CustomerMemberDto updateTierAndStatus(String customerId, UpdateTierStatusRequest request) {
        UserEntity user = userRepository.findById(customerId)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));

        user.setMemberTier(request.getTier());
        user.setStatus(request.getStatus());
        if (request.getStatus() == AccountStatus.LOCKED) {
            user.setTokenVersion(user.getTokenVersion() + 1);
            refreshTokenRepository.revokeAllActiveByUserId(user.getId());
        }

        UserEntity saved = userRepository.save(user);
        return CustomerMemberDto.from(saved);
    }

    /**
     * Called by payment-service after a settled payment: accumulates spend and auto-upgrades loyalty tier.
     * Thresholds mirror the Frontend CRM: GOLD >= 2,000,000 VND, ROASTER_VIP >= 4,500,000 VND. Never downgrades.
     */
    @Transactional
    public CustomerMemberDto recordPurchase(String userId, long amountVnd) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));

        user.setOrdersCount(user.getOrdersCount() + 1);
        user.setTotalSpent(user.getTotalSpent() + amountVnd);
        user.setMemberTier(computeTier(user.getTotalSpent(), user.getMemberTier()));

        return CustomerMemberDto.from(userRepository.save(user));
    }

    static MemberTier computeTier(long totalSpent, MemberTier current) {
        if (totalSpent >= 4_500_000L) {
            return MemberTier.ROASTER_VIP;
        }
        if (totalSpent >= 2_000_000L && current == MemberTier.MEMBER) {
            return MemberTier.GOLD;
        }
        return current;
    }
}

