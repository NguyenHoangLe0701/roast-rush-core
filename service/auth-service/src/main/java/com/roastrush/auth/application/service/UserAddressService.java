package com.roastrush.auth.application.service;

import com.roastrush.auth.application.dto.UpsertUserAddressRequest;
import com.roastrush.auth.application.dto.UserAddressDto;
import com.roastrush.auth.domain.entity.UserAddressEntity;
import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.repository.UserAddressRepository;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.exception.AuthErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserAddressService {

    private final UserRepository userRepository;
    private final UserAddressRepository userAddressRepository;

    @Transactional(readOnly = true)
    public List<UserAddressDto> listAddresses(String email) {
        UserEntity user = resolveUser(email);
        return userAddressRepository.findByUserIdOrderByDefaultAddressDescUpdatedAtDesc(user.getId())
                .stream()
                .map(UserAddressDto::from)
                .toList();
    }

    @Transactional
    public UserAddressDto createAddress(String email, UpsertUserAddressRequest req) {
        UserEntity user = resolveUser(email);
        boolean isFirst = userAddressRepository.countByUserId(user.getId()) == 0;
        boolean makeDefault = isFirst || req.isDefaultAddress();
        if (makeDefault) {
            clearDefaultForUser(user.getId());
        }

        UserAddressEntity entity = UserAddressEntity.builder()
                .id("addr-" + UUID.randomUUID().toString().substring(0, 8))
                .userId(user.getId())
                .label(StringUtils.hasText(req.getLabel()) ? req.getLabel().trim() : "Nhà riêng")
                .recipientName(req.getRecipientName().trim())
                .recipientPhone(normalizePhone(req.getRecipientPhone()))
                .province(req.getProvince().trim())
                .district(trimOrNull(req.getDistrict()))
                .ward(trimOrNull(req.getWard()))
                .streetAddress(req.getStreetAddress().trim())
                .defaultAddress(makeDefault)
                .build();
        UserAddressEntity saved = userAddressRepository.save(entity);
        UserAddressDto dto = UserAddressDto.from(saved);
        if (makeDefault) {
            syncUserDefaultAddress(user, dto.getFullAddress());
        }
        return dto;
    }

    @Transactional
    public UserAddressDto updateAddress(String email, String addressId, UpsertUserAddressRequest req) {
        UserEntity user = resolveUser(email);
        UserAddressEntity entity = userAddressRepository.findByIdAndUserId(addressId, user.getId())
                .orElseThrow(() -> new AppException(AuthErrorCode.ADDRESS_NOT_FOUND));

        boolean makeDefault = req.isDefaultAddress() || entity.isDefaultAddress();
        if (req.isDefaultAddress()) {
            clearDefaultForUser(user.getId());
        }

        entity.setLabel(StringUtils.hasText(req.getLabel()) ? req.getLabel().trim() : "Nhà riêng");
        entity.setRecipientName(req.getRecipientName().trim());
        entity.setRecipientPhone(normalizePhone(req.getRecipientPhone()));
        entity.setProvince(req.getProvince().trim());
        entity.setDistrict(trimOrNull(req.getDistrict()));
        entity.setWard(trimOrNull(req.getWard()));
        entity.setStreetAddress(req.getStreetAddress().trim());
        entity.setDefaultAddress(makeDefault);

        UserAddressDto dto = UserAddressDto.from(userAddressRepository.save(entity));
        if (makeDefault) {
            syncUserDefaultAddress(user, dto.getFullAddress());
        }
        return dto;
    }

    @Transactional
    public List<UserAddressDto> setDefaultAddress(String email, String addressId) {
        UserEntity user = resolveUser(email);
        UserAddressEntity target = userAddressRepository.findByIdAndUserId(addressId, user.getId())
                .orElseThrow(() -> new AppException(AuthErrorCode.ADDRESS_NOT_FOUND));

        clearDefaultForUser(user.getId());
        target.setDefaultAddress(true);
        UserAddressDto dto = UserAddressDto.from(userAddressRepository.save(target));
        syncUserDefaultAddress(user, dto.getFullAddress());
        return listAddresses(email);
    }

    @Transactional
    public List<UserAddressDto> deleteAddress(String email, String addressId) {
        UserEntity user = resolveUser(email);
        UserAddressEntity target = userAddressRepository.findByIdAndUserId(addressId, user.getId())
                .orElseThrow(() -> new AppException(AuthErrorCode.ADDRESS_NOT_FOUND));

        boolean wasDefault = target.isDefaultAddress();
        userAddressRepository.delete(target);
        userAddressRepository.flush();

        List<UserAddressEntity> remaining =
                userAddressRepository.findByUserIdOrderByDefaultAddressDescUpdatedAtDesc(user.getId());
        if (wasDefault && !remaining.isEmpty()) {
            UserAddressEntity promoted = remaining.get(0);
            promoted.setDefaultAddress(true);
            userAddressRepository.save(promoted);
            syncUserDefaultAddress(user, UserAddressDto.from(promoted).getFullAddress());
        }
        return remaining.stream().map(UserAddressDto::from).toList();
    }

    private void clearDefaultForUser(String userId) {
        List<UserAddressEntity> current =
                userAddressRepository.findByUserIdOrderByDefaultAddressDescUpdatedAtDesc(userId);
        for (UserAddressEntity addr : current) {
            if (addr.isDefaultAddress()) {
                addr.setDefaultAddress(false);
                userAddressRepository.save(addr);
            }
        }
    }

    private void syncUserDefaultAddress(UserEntity user, String fullAddress) {
        if (StringUtils.hasText(fullAddress)) {
            user.setDefaultAddress(fullAddress);
            userRepository.save(user);
        }
    }

    private UserEntity resolveUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));
    }

    private String normalizePhone(String raw) {
        String trimmed = raw.trim().replaceAll("\\s+", "");
        if (trimmed.startsWith("+84")) {
            return "0" + trimmed.substring(3);
        }
        return trimmed;
    }

    private String trimOrNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}

