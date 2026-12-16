package com.roastrush.auth.application.service;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.entity.UserWishlistEntity;
import com.roastrush.auth.domain.repository.UserRepository;
import com.roastrush.auth.domain.repository.UserWishlistRepository;
import com.roastrush.common.exception.AppException;
import com.roastrush.common.exception.AuthErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class WishlistApplicationService {

    private final UserRepository userRepository;
    private final UserWishlistRepository userWishlistRepository;

    @Transactional(readOnly = true)
    public List<String> getWishlistProductIds(String email) {
        UserEntity user = resolveUser(email);
        return userWishlistRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream()
                .map(UserWishlistEntity::getProductId)
                .toList();
    }

    @Transactional
    public List<String> addToWishlist(String email, String productId) {
        UserEntity user = resolveUser(email);
        if (!userWishlistRepository.existsByUserIdAndProductId(user.getId(), productId)) {
            userWishlistRepository.save(UserWishlistEntity.builder()
                    .id("wl-" + UUID.randomUUID().toString().substring(0, 8))
                    .userId(user.getId())
                    .productId(productId)
                    .build());
        }
        return getWishlistProductIds(email);
    }

    @Transactional
    public List<String> removeFromWishlist(String email, String productId) {
        UserEntity user = resolveUser(email);
        userWishlistRepository.deleteByUserIdAndProductId(user.getId(), productId);
        return getWishlistProductIds(email);
    }

    private UserEntity resolveUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new AppException(AuthErrorCode.AUTH_USER_NOT_FOUND));
    }
}

