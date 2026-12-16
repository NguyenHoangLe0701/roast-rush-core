package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.ProductSkuEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductSkuRepository extends JpaRepository<ProductSkuEntity, String> {

    List<ProductSkuEntity> findByProductIdOrderByWeightGramsAsc(String productId);

    List<ProductSkuEntity> findByProductIdAndActiveTrueOrderByWeightGramsAsc(String productId);

    List<ProductSkuEntity> findByProductIdInAndActiveTrueOrderByWeightGramsAsc(List<String> productIds);

    Optional<ProductSkuEntity> findBySkuCode(String skuCode);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ProductSkuEntity s SET s.availableStock = s.availableStock - :qty "
            + "WHERE s.id = :skuId AND s.active = true AND s.availableStock >= :qty")
    int decrementStockAtomically(@Param("skuId") String skuId, @Param("qty") int qty);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ProductSkuEntity s SET s.availableStock = s.availableStock + :qty WHERE s.id = :skuId")
    int incrementStockAtomically(@Param("skuId") String skuId, @Param("qty") int qty);
}

