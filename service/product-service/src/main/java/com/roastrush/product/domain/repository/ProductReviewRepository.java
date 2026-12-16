package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.ProductReviewEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductReviewRepository extends JpaRepository<ProductReviewEntity, String> {

    List<ProductReviewEntity> findByProductIdOrderByCreatedAtDesc(String productId);

    List<ProductReviewEntity> findAllByOrderByCreatedAtDesc();
}

