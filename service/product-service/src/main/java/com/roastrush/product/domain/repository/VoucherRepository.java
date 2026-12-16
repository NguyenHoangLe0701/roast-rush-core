package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.VoucherEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VoucherRepository extends JpaRepository<VoucherEntity, String> {
}

