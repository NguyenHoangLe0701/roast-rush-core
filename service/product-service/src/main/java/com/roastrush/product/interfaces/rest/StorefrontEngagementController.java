package com.roastrush.product.interfaces.rest;

import com.roastrush.common.dto.ApiResponse;
import com.roastrush.product.application.dto.CreateReviewRequest;
import com.roastrush.product.application.dto.NewsletterSubscriberDto;
import com.roastrush.product.application.dto.ProductReviewDto;
import com.roastrush.product.application.dto.SubscribeNewsletterRequest;
import com.roastrush.product.application.service.StorefrontEngagementService;
import com.roastrush.product.infrastructure.client.AdminAuditClient;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class StorefrontEngagementController {

    private final StorefrontEngagementService engagementService;
    private final AdminAuditClient adminAuditClient;

    @GetMapping("/products/{productId}/reviews")
    public ResponseEntity<ApiResponse<List<ProductReviewDto>>> listProductReviews(@PathVariable String productId) {
        return ResponseEntity.ok(ApiResponse.ok(engagementService.listReviewsByProduct(productId)));
    }

    @PostMapping("/products/{productId}/reviews")
    public ResponseEntity<ApiResponse<ProductReviewDto>> createProductReview(
            @PathVariable String productId,
            @RequestHeader(value = "X-User-Id", required = false) String userId,
            @RequestHeader(value = "X-User-Email", required = false) String userEmail,
            @Valid @RequestBody CreateReviewRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã lưu đánh giá hương vị của bạn.",
                engagementService.createReview(productId, userId, userEmail, request)
        ));
    }

    @GetMapping("/admin/reviews")
    public ResponseEntity<ApiResponse<List<ProductReviewDto>>> listAllReviewsForAdmin(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer rating
    ) {
        return ResponseEntity.ok(ApiResponse.ok(engagementService.listAllReviewsForAdmin(keyword, rating)));
    }

    @DeleteMapping("/admin/reviews/{reviewId}")
    public ResponseEntity<ApiResponse<Void>> deleteReview(
            @PathVariable String reviewId,
            @RequestHeader(value = "X-User-Id", required = false) String actorId,
            @RequestHeader(value = "X-User-Email", required = false) String actorEmail
    ) {
        engagementService.deleteReview(reviewId);
        adminAuditClient.record(
                actorId,
                actorEmail,
                "REVIEW_DELETED",
                "REVIEW",
                reviewId,
                "Kiểm duyệt xóa đánh giá sản phẩm " + reviewId,
                null,
                "deleted=true"
        );
        return ResponseEntity.ok(ApiResponse.ok("Đã xóa đánh giá sản phẩm.", null));
    }

    @PostMapping("/newsletter/subscribe")
    public ResponseEntity<ApiResponse<NewsletterSubscriberDto>> subscribeNewsletter(
            @Valid @RequestBody SubscribeNewsletterRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Đã đăng ký nhận thông báo sớm Flash Sale thành công.",
                engagementService.subscribeNewsletter(request.getEmail())
        ));
    }

    @GetMapping("/admin/newsletter")
    public ResponseEntity<ApiResponse<List<NewsletterSubscriberDto>>> listNewsletterSubscribers() {
        return ResponseEntity.ok(ApiResponse.ok(engagementService.listNewsletterSubscribers()));
    }
}

