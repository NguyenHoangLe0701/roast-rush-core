package com.roastrush.auth.infrastructure.seed;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.domain.model.UserRole;
import com.roastrush.auth.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.UUID;

/**
 * Bootstraps a single production Admin account from environment variables
 * when running under the `prod` profile without seeding demo customers.
 */
@Slf4j
@Component
@Profile("prod")
@RequiredArgsConstructor
public class AdminBootstrapInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.bootstrap-email:}")
    private String bootstrapEmail;

    @Value("${app.admin.bootstrap-password:}")
    private String bootstrapPassword;

    @Override
    public void run(String... args) {
        if (!StringUtils.hasText(bootstrapEmail) || !StringUtils.hasText(bootstrapPassword)) {
            return;
        }
        String normalized = bootstrapEmail.trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalized)) {
            return;
        }
        userRepository.save(UserEntity.builder()
                .id("usr-admin-" + UUID.randomUUID().toString().substring(0, 6))
                .fullName("RoastRush System Administrator")
                .email(normalized)
                .phone("0900000000")
                .passwordHash(passwordEncoder.encode(bootstrapPassword))
                .defaultAddress("")
                .role(UserRole.ADMIN)
                .memberTier(MemberTier.ROASTER_VIP)
                .status(AccountStatus.ACTIVE)
                .ordersCount(0)
                .totalSpent(0L)
                .tokenVersion(0)
                .build());
        log.info("Bootstrapped production admin account for {}", normalized);
    }
}

