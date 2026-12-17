package com.roastrush.payment.domain.entity;

import com.roastrush.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "system_settings")
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class SystemSettingsEntity extends BaseEntity {

    public static final String DEFAULT_ID = "default";

    @Id
    @Column(name = "id", length = 32, nullable = false, updatable = false)
    @Builder.Default
    private String id = DEFAULT_ID;

    @Column(name = "reservation_ttl_minutes", nullable = false)
    @Builder.Default
    private int reservationTtlMinutes = 15;

    @Column(name = "free_shipping_threshold_vnd", nullable = false)
    @Builder.Default
    private long freeShippingThresholdVnd = 500_000L;

    @Column(name = "vnpay_enabled", nullable = false)
    @Builder.Default
    private boolean vnpayEnabled = true;

    @Column(name = "vnpay_verify_hmac", nullable = false)
    @Builder.Default
    private boolean vnpayVerifyHmac = true;

    @Column(name = "momo_enabled", nullable = false)
    @Builder.Default
    private boolean momoEnabled = true;

    @Column(name = "momo_verify_hmac", nullable = false)
    @Builder.Default
    private boolean momoVerifyHmac = true;

    @Column(name = "cod_enabled", nullable = false)
    @Builder.Default
    private boolean codEnabled = true;

    @Column(name = "vietqr_enabled", nullable = false)
    @Builder.Default
    private boolean vietqrEnabled = true;
}

