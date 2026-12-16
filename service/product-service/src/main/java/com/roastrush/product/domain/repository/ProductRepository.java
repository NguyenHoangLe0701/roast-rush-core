package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.ProductEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<ProductEntity, String>, JpaSpecificationExecutor<ProductEntity> {

    List<ProductEntity> findByActiveTrue();

    Optional<ProductEntity> findBySlug(String slug);

    Optional<ProductEntity> findBySkuCode(String skuCode);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ProductEntity p SET p.availableStock = p.availableStock - :qty "
            + "WHERE p.id = :productId AND p.active = true AND p.availableStock >= :qty")
    int decrementStockAtomically(@Param("productId") String productId, @Param("qty") int qty);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE ProductEntity p SET p.availableStock = p.availableStock + :qty WHERE p.id = :productId")
    int incrementStockAtomically(@Param("productId") String productId, @Param("qty") int qty);
}

