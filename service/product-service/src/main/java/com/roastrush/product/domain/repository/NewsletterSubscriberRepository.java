package com.roastrush.product.domain.repository;

import com.roastrush.product.domain.entity.NewsletterSubscriberEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NewsletterSubscriberRepository extends JpaRepository<NewsletterSubscriberEntity, String> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<NewsletterSubscriberEntity> findByEmailIgnoreCase(String email);

    List<NewsletterSubscriberEntity> findAllByOrderByCreatedAtDesc();
}

