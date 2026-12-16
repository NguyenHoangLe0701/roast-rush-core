package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.FlashSaleCampaignEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FlashSaleCampaignRepository extends JpaRepository<FlashSaleCampaignEntity, String> {

    List<FlashSaleCampaignEntity> findAllByOrderByStartTimeDesc();

    Optional<FlashSaleCampaignEntity> findFirstByStatusOrderByStartTimeDesc(String status);
}

