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
import com.roastrush.common.dto.PageResponse;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.exception.AuthErrorCode;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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

    @Transactional(readOnly = true)
    public PageResponse<CustomerMemberDto> listCustomersPage(
            int page,
            int size,
            String keyword,
            MemberTier tier,
            AccountStatus status,
            String sortBy
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Pageable pageable = PageRequest.of(safePage, safeSize, buildCustomerSort(sortBy));
        Specification<UserEntity> spec = buildCustomerSpecification(keyword, tier, status);

        Page<UserEntity> result = userRepository.findAll(spec, pageable);
        List<CustomerMemberDto> content = result.getContent().stream()
                .map(CustomerMemberDto::from)
                .toList();
        return PageResponse.of(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public byte[] exportCustomersCsv(
            String keyword,
            MemberTier tier,
            AccountStatus status,
            String sortBy
    ) {
        List<UserEntity> users = userRepository.findAll(
                buildCustomerSpecification(keyword, tier, status),
                buildCustomerSort(sortBy)
        );
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("Ma_KH,Ho_Ten,Email,So_Dien_Thoai,Dia_Chi,Hang_The,Trang_Thai,So_Don,Tong_Chi_Tieu_VND,Ngay_Tham_Gia\n");
        for (UserEntity u : users) {
            sb.append(csvCell(u.getId())).append(',')
                    .append(csvCell(u.getFullName())).append(',')
                    .append(csvCell(u.getEmail())).append(',')
                    .append(csvCell(u.getPhone())).append(',')
                    .append(csvCell(u.getDefaultAddress())).append(',')
                    .append(csvCell(u.getMemberTier() != null ? u.getMemberTier().name() : "")).append(',')
                    .append(csvCell(u.getStatus() != null ? u.getStatus().name() : "")).append(',')
                    .append(u.getOrdersCount()).append(',')
                    .append(u.getTotalSpent()).append(',')
                    .append(csvCell(u.getCreatedAt() != null ? u.getCreatedAt().toString() : ""))
                    .append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private Sort buildCustomerSort(String sortBy) {
        return switch (sortBy != null ? sortBy.toUpperCase(Locale.ROOT) : "SPENT_DESC") {
            case "ORDERS_DESC" -> Sort.by(Sort.Direction.DESC, "ordersCount");
            case "JOINED_DESC" -> Sort.by(Sort.Direction.DESC, "createdAt");
            default -> Sort.by(Sort.Direction.DESC, "totalSpent");
        };
    }

    private Specification<UserEntity> buildCustomerSpecification(
            String keyword,
            MemberTier tier,
            AccountStatus status
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("role"), UserRole.CUSTOMER));
            if (tier != null) {
                predicates.add(cb.equal(root.get("memberTier"), tier));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (StringUtils.hasText(keyword)) {
                String pattern = "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern),
                        cb.like(cb.lower(root.get("phone")), pattern),
                        cb.like(cb.lower(root.get("defaultAddress")), pattern),
                        cb.like(cb.lower(root.get("id")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private String csvCell(String raw) {
        if (raw == null) {
            return "\"\"";
        }
        return "\"" + raw.replace("\"", "\"\"") + "\"";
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

