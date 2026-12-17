package com.roastrush.auth;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.domain.model.UserRole;
import com.roastrush.auth.infrastructure.security.JwtTokenProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class AuthTokenSecurityUnitTest {

    private JwtTokenProvider buildProvider(long expirationMs) {
        JwtTokenProvider provider = new JwtTokenProvider();
        ReflectionTestUtils.setField(provider, "jwtSecret", "roastrush_specialty_coffee_local_jwt_signing_key_2026_secure");
        ReflectionTestUtils.setField(provider, "expirationMs", expirationMs);
        ReflectionTestUtils.invokeMethod(provider, "init");
        return provider;
    }

    private UserEntity sampleUser() {
        return UserEntity.builder()
                .id("usr-unit-01")
                .email("unit@roastrush.io")
                .fullName("Unit Test")
                .phone("0908123456")
                .passwordHash("hashed")
                .role(UserRole.CUSTOMER)
                .memberTier(MemberTier.MEMBER)
                .status(AccountStatus.ACTIVE)
                .tokenVersion(0)
                .build();
    }

    @Test
    @DisplayName("[AUTH-009] Expired JWT token must be rejected by validateToken")
    void expiredJwt_isRejected() {
        JwtTokenProvider expiredProvider = buildProvider(-10_000L);
        String expiredToken = expiredProvider.generateToken(sampleUser());

        assertThat(expiredProvider.validateToken(expiredToken)).isFalse();
    }

    @Test
    @DisplayName("[AUTH-012] Tampered JWT payload (changing role to ADMIN) must fail signature verification")
    void tamperedJwtPayload_isRejected() {
        JwtTokenProvider provider = buildProvider(900_000L);
        String validToken = provider.generateToken(sampleUser());
        assertThat(provider.validateToken(validToken)).isTrue();

        String[] parts = validToken.split("\\.");
        String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String tamperedJson = payloadJson.replace("\"CUSTOMER\"", "\"ADMIN\"");
        String tamperedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(tamperedJson.getBytes(StandardCharsets.UTF_8));
        String forgedToken = parts[0] + "." + tamperedPayload + "." + parts[2];

        assertThat(provider.validateToken(forgedToken)).isFalse();
    }
}
