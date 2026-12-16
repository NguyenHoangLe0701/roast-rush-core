package com.roastrush.payment.infrastructure.crypto;

import com.roastrush.payment.domain.model.PaymentProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
public class HmacSignatureService {

    @Value("${app.payment.vnpay-hmac-secret}")
    private String vnpaySecret;

    @Value("${app.payment.momo-hmac-secret}")
    private String momoSecret;

    public String buildCanonicalPayload(String orderCode, String transactionRef, long amountVnd) {
        return orderCode + "|" + transactionRef + "|" + amountVnd;
    }

    public String sign(PaymentProvider provider, String payload) {
        if (provider == PaymentProvider.VNPAY) {
            return signHmacSha512(payload, vnpaySecret);
        }
        return signHmacSha256(payload, momoSecret);
    }

    public boolean verify(PaymentProvider provider, String payload, String providedSignature) {
        if (!StringUtils.hasText(providedSignature)) {
            return false;
        }
        String expected = sign(provider, payload);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    public String signHmacSha512(String payload, String secret) {
        return computeHmac("HmacSHA512", payload, secret);
    }

    public String signHmacSha256(String payload, String secret) {
        return computeHmac("HmacSHA256", payload, secret);
    }

    private String computeHmac(String algorithm, String payload, String secret) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), algorithm));
            byte[] raw = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(raw.length * 2);
            for (byte b : raw) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute HMAC signature with " + algorithm, ex);
        }
    }
}

