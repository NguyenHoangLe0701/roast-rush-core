package com.roastrush.order.domain.repository;

import com.roastrush.order.domain.entity.OrderItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItemEntity, String> {

    List<OrderItemEntity> findByOrderId(String orderId);

    List<OrderItemEntity> findByOrderIdIn(List<String> orderIds);
}

