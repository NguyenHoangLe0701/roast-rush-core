package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.VoucherEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoucherRepository extends JpaRepository<VoucherEntity, String> {

    @Modifying
    @Query("UPDATE VoucherEntity v SET v.usedCount = v.usedCount + 1 "
            + "WHERE v.code = :code AND v.active = true "
            + "AND (v.usageLimit IS NULL OR v.usedCount < v.usageLimit)")
    int incrementUsedCountAtomically(@Param("code") String code);
}

