package com.roastrush.order.domain.repository;

import com.roastrush.order.domain.entity.OrderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<OrderEntity, String>, JpaSpecificationExecutor<OrderEntity> {

    Optional<OrderEntity> findByOrderCode(String orderCode);

    List<OrderEntity> findByOrderCodeIn(List<String> orderCodes);

    List<OrderEntity> findByUserIdOrderByCreatedAtDesc(String userId);

    List<OrderEntity> findAllByOrderByCreatedAtDesc();
}

