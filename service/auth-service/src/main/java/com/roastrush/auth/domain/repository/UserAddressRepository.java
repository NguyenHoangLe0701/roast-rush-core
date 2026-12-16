package com.roastrush.auth.domain.repository;

import com.roastrush.auth.domain.entity.UserAddressEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserAddressRepository extends JpaRepository<UserAddressEntity, String> {

    List<UserAddressEntity> findByUserIdOrderByDefaultAddressDescUpdatedAtDesc(String userId);

    Optional<UserAddressEntity> findByIdAndUserId(String id, String userId);

    long countByUserId(String userId);
}

