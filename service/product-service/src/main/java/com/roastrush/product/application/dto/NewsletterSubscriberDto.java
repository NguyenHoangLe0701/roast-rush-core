package com.roastrush.product.application.dto;

import com.roastrush.product.domain.entity.NewsletterSubscriberEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NewsletterSubscriberDto {

    private String id;
    private String email;
    private String createdAt;

    public static NewsletterSubscriberDto from(NewsletterSubscriberEntity entity) {
        return NewsletterSubscriberDto.builder()
                .id(entity.getId())
                .email(entity.getEmail())
                .createdAt(entity.getCreatedAt() != null ? entity.getCreatedAt().toString() : Instant.now().toString())
                .build();
    }
}

