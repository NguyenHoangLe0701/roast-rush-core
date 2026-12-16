package com.roastrush.product.application.service;

import com.roastrush.common.exception.AppException;
import com.roastrush.product.application.dto.CreateReviewRequest;
import com.roastrush.product.application.dto.NewsletterSubscriberDto;
import com.roastrush.product.application.dto.ProductReviewDto;
import com.roastrush.product.domain.entity.NewsletterSubscriberEntity;
import com.roastrush.product.domain.entity.ProductReviewEntity;
import com.roastrush.product.domain.model.ProductErrorCode;
import com.roastrush.product.domain.repository.NewsletterSubscriberRepository;
import com.roastrush.product.domain.repository.ProductRepository;
import com.roastrush.product.domain.repository.ProductReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StorefrontEngagementService {

    private final ProductRepository productRepository;
    private final ProductReviewRepository productReviewRepository;
    private final NewsletterSubscriberRepository newsletterSubscriberRepository;

    @Transactional(readOnly = true)
    public List<ProductReviewDto> listReviewsByProduct(String productId) {
        return productReviewRepository.findByProductIdOrderByCreatedAtDesc(productId)
                .stream()
                .map(ProductReviewDto::from)
                .toList();
    }

    @Transactional
    public ProductReviewDto createReview(
            String productId,
            String userId,
            String userEmail,
            CreateReviewRequest req
    ) {
        if (!StringUtils.hasText(userId)) {
            throw new AppException(ProductErrorCode.REVIEW_UNAUTHORIZED);
        }
        if (!productRepository.existsById(productId)) {
            throw new AppException(ProductErrorCode.PRODUCT_NOT_FOUND);
        }

        String displayAuthor = StringUtils.hasText(req.getAuthorName())
                ? req.getAuthorName().trim()
                : (StringUtils.hasText(userEmail) ? userEmail.split("@")[0] : "Khách hàng RoastRush");
        String brewMethod = StringUtils.hasText(req.getBrewMethod())
                ? req.getBrewMethod().trim()
                : "Pour Over V60";

        ProductReviewEntity entity = ProductReviewEntity.builder()
                .id("rev-" + UUID.randomUUID().toString().substring(0, 8))
                .productId(productId)
                .userId(userId.trim())
                .authorName(displayAuthor)
                .rating(req.getRating())
                .brewMethod(brewMethod)
                .comment(req.getComment().trim())
                .verifiedPurchase(true)
                .build();
        return ProductReviewDto.from(productReviewRepository.save(entity));
    }

    @Transactional
    public void deleteReview(String reviewId) {
        if (!productReviewRepository.existsById(reviewId)) {
            throw new AppException(ProductErrorCode.REVIEW_NOT_FOUND);
        }
        productReviewRepository.deleteById(reviewId);
    }

    @Transactional
    public NewsletterSubscriberDto subscribeNewsletter(String rawEmail) {
        String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
        NewsletterSubscriberEntity entity = newsletterSubscriberRepository
                .findByEmailIgnoreCase(normalized)
                .orElseGet(() -> newsletterSubscriberRepository.save(NewsletterSubscriberEntity.builder()
                        .id("news-" + UUID.randomUUID().toString().substring(0, 8))
                        .email(normalized)
                        .build()));
        return NewsletterSubscriberDto.from(entity);
    }

    @Transactional(readOnly = true)
    public List<NewsletterSubscriberDto> listNewsletterSubscribers() {
        return newsletterSubscriberRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(NewsletterSubscriberDto::from)
                .toList();
    }
}

