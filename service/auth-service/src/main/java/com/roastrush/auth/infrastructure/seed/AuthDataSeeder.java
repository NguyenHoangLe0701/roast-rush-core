package com.roastrush.auth.infrastructure.seed;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.AccountStatus;
import com.roastrush.auth.domain.model.MemberTier;
import com.roastrush.auth.domain.model.UserRole;
import com.roastrush.auth.domain.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@Profile("!prod")
@RequiredArgsConstructor
public class AuthDataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        String defaultCustomerHash = passwordEncoder.encode("12345678");
        String adminHash = passwordEncoder.encode("admin123456");

        List<UserEntity> seeds = List.of(
                buildUser("usr-admin-01", "Quản Trị Viên RoastRush", "admin@roastrush.vn", "0908123456",
                        "68 Nguyễn Huệ, P. Bến Nghé, Quận 1, TP. HCM", adminHash,
                        UserRole.ADMIN, MemberTier.ROASTER_VIP, AccountStatus.ACTIVE, 0, 0L,
                        "2026-07-01T08:00:00+07:00"),
                buildUser("cus-01", "Nguyễn Minh Quân", "minhquan@roastrush.vn", "0908123456",
                        "68 Nguyễn Huệ, P. Bến Nghé, Quận 1, TP. HCM", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.ROASTER_VIP, AccountStatus.ACTIVE, 6, 5890000L,
                        "2026-08-14T09:30:00+07:00"),
                buildUser("cus-02", "Trần Hoàng Nam", "hoangnam@gmail.com", "0912345678",
                        "124 Điện Biên Phủ, Quận 3, TP. HCM", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.ROASTER_VIP, AccountStatus.ACTIVE, 5, 4620000L,
                        "2026-09-02T14:15:00+07:00"),
                buildUser("cus-03", "Lê Thu Hà", "thuha.le@company.vn", "0987654321",
                        "45 Lý Thường Kiệt, Q. Hoàn Kiếm, Hà Nội", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.GOLD, AccountStatus.ACTIVE, 4, 3140000L,
                        "2026-09-18T11:20:00+07:00"),
                buildUser("cus-04", "Phạm Quốc Bảo", "quocbao.coffee@gmail.com", "0903456789",
                        "18 Bạch Đằng, Q. Hải Châu, Đà Nẵng", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.GOLD, AccountStatus.ACTIVE, 3, 2490000L,
                        "2026-10-01T08:45:00+07:00"),
                buildUser("cus-05", "Vũ Ngọc Ánh", "ngocanh.vu@studio.vn", "0938112233",
                        "205 Thảo Điền, TP. Thủ Đức, TP. HCM", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.ROASTER_VIP, AccountStatus.ACTIVE, 7, 6410000L,
                        "2026-07-22T16:10:00+07:00"),
                buildUser("cus-06", "Đặng Hữu Phước", "huuphuoc.dang@outlook.com", "0977445566",
                        "89 Phan Chu Trinh, TP. Đà Lạt, Lâm Đồng", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.GOLD, AccountStatus.ACTIVE, 3, 2150000L,
                        "2026-10-12T10:00:00+07:00"),
                buildUser("cus-07", "Hoàng Gia Huy", "giahuy.dev@gmail.com", "0909887766",
                        "12 Nguyễn Trãi, Q. Thanh Xuân, Hà Nội", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.MEMBER, AccountStatus.ACTIVE, 2, 1270000L,
                        "2026-10-25T19:30:00+07:00"),
                buildUser("cus-08", "Bùi Thanh Trúc", "thanhtruc.bui@gmail.com", "0918223344",
                        "302 Cách Mạng Tháng 8, Quận 10, TP. HCM", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.MEMBER, AccountStatus.ACTIVE, 1, 680000L,
                        "2026-11-02T13:25:00+07:00"),
                buildUser("cus-09", "Ngô Đức Thịnh", "ducthinh.ngo@fpt.edu.vn", "0966334455",
                        "Lô E2a-7, Khu Công Nghệ Cao, TP. Thủ Đức", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.GOLD, AccountStatus.ACTIVE, 3, 2680000L,
                        "2026-10-19T09:15:00+07:00"),
                buildUser("cus-10", "Lý Mỹ Linh", "mylinh.design@icloud.com", "0902556677",
                        "54 Pasteur, Q. Hải Châu, Đà Nẵng", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.MEMBER, AccountStatus.LOCKED, 1, 420000L,
                        "2026-11-06T17:40:00+07:00"),
                buildUser("cus-11", "Trương Tấn Tài", "tantai.truong@gmail.com", "0945998877",
                        "15 Trần Phú, TP. Nha Trang, Khánh Hòa", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.MEMBER, AccountStatus.ACTIVE, 2, 1180000L,
                        "2026-11-10T11:05:00+07:00"),
                buildUser("cus-12", "Đỗ Hải Yến", "haiyen.do@agency.vn", "0914667788",
                        "72 Bà Triệu, Q. Hai Bà Trưng, Hà Nội", defaultCustomerHash,
                        UserRole.CUSTOMER, MemberTier.ROASTER_VIP, AccountStatus.ACTIVE, 5, 4920000L,
                        "2026-08-29T15:50:00+07:00")
        );

        userRepository.saveAll(seeds);
        log.info("Seeded {} users/customers into auth-service database.", seeds.size());
    }

    private UserEntity buildUser(
            String id,
            String fullName,
            String email,
            String phone,
            String address,
            String passwordHash,
            UserRole role,
            MemberTier tier,
            AccountStatus status,
            int ordersCount,
            long totalSpent,
            String joinedAtIso
    ) {
        UserEntity entity = UserEntity.builder()
                .id(id)
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .passwordHash(passwordHash)
                .defaultAddress(address)
                .role(role)
                .memberTier(tier)
                .status(status)
                .ordersCount(ordersCount)
                .totalSpent(totalSpent)
                .build();
        entity.setCreatedAt(Instant.parse(joinedAtIso));
        return entity;
    }
}

