package com.roastrush.auth.domain.repository;

import com.roastrush.auth.domain.entity.UserEntity;
import com.roastrush.auth.domain.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, String>, JpaSpecificationExecutor<UserEntity> {

    Optional<UserEntity> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<UserEntity> findByRoleOrderByTotalSpentDesc(UserRole role);

    List<UserEntity> findAllByOrderByTotalSpentDesc();
}

