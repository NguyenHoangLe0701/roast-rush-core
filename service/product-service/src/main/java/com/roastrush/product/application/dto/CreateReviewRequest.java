package com.roastrush.product.application.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateReviewRequest {

    @Min(1)
    @Max(5)
    private int rating;

    private String brewMethod;

    @NotBlank
    @Size(max = 1000)
    private String comment;

    private String authorName;
}

