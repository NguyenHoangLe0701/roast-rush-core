package com.roastrush.auth.application.dto;

import com.roastrush.auth.domain.entity.UserAddressEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.util.StringUtils;

import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserAddressDto {

    private String id;
    private String label;
    private String recipientName;
    private String recipientPhone;
    private String province;
    private String district;
    private String ward;
    private String streetAddress;
    private boolean defaultAddress;
    private String fullAddress;

    public static UserAddressDto from(UserAddressEntity e) {
        String formattedFull = Stream.of(e.getStreetAddress(), e.getWard(), e.getDistrict(), e.getProvince())
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(", "));
        return UserAddressDto.builder()
                .id(e.getId())
                .label(e.getLabel())
                .recipientName(e.getRecipientName())
                .recipientPhone(e.getRecipientPhone())
                .province(e.getProvince())
                .district(e.getDistrict())
                .ward(e.getWard())
                .streetAddress(e.getStreetAddress())
                .defaultAddress(e.isDefaultAddress())
                .fullAddress(formattedFull)
                .build();
    }
}

