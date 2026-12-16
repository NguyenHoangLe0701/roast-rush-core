package com.roastrush.order.domain.repository;

import com.roastrush.order.domain.entity.UserCartItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserCartItemRepository extends JpaRepository<UserCartItemEntity, String> {

    List<UserCartItemEntity> findByUserIdOrderByCreatedAtAsc(String userId);

    void deleteByUserId(String userId);
}

