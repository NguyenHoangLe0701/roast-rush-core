package com.roastrush.auth.domain.repository;

import com.roastrush.auth.domain.entity.UserWishlistEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserWishlistRepository extends JpaRepository<UserWishlistEntity, String> {

    List<UserWishlistEntity> findByUserIdOrderByCreatedAtDesc(String userId);

    boolean existsByUserIdAndProductId(String userId, String productId);

    void deleteByUserIdAndProductId(String userId, String productId);
}

