package com.roastrush.auth.domain.repository;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, String> {

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<UserEntity> findByRoleOrderByTotalSpentDesc(UserRole role);

    List<UserEntity> findAllByOrderByTotalSpentDesc();
}

