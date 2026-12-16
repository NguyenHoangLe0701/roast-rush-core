package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.FlashSaleItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FlashSaleItemRepository extends JpaRepository<FlashSaleItemEntity, String> {

    List<FlashSaleItemEntity> findByCampaignId(String campaignId);

    @Modifying
    @Query("UPDATE FlashSaleItemEntity f SET f.remainingStock = f.remainingStock - :qty, f.soldQuantity = f.soldQuantity + :qty WHERE f.id = :id AND f.remainingStock >= :qty")
    int decrementStockAtomically(@Param("id") String id, @Param("qty") int qty);

    @Modifying
    @Query("UPDATE FlashSaleItemEntity f SET f.remainingStock = f.remainingStock + :qty, f.soldQuantity = CASE WHEN f.soldQuantity >= :qty THEN f.soldQuantity - :qty ELSE 0 END WHERE f.id = :id")
    int incrementStockAtomically(@Param("id") String id, @Param("qty") int qty);
}

