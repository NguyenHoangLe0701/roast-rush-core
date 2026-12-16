package com.roastrush.payment.infrastructure.crypto;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.TreeMap;

/**
 * Helper implementing VNPay v2.1.0 sorted query construction and HMAC-SHA512 verification.
 */
@Component
@RequiredArgsConstructor
public class VnPayGatewayHelper {

    private static final DateTimeFormatter VNPAY_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss").withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final HmacSignatureService hmacSignatureService;

    public String buildPaymentUrl(
            String payUrl,
            String tmnCode,
            String hmacSecret,
            String txnRef,
            String orderCode,
            long amountVnd,
            String returnUrl,
            String ipAddr,
            int ttlMinutes
    ) {
        Instant now = Instant.now();
        Instant expireAt = now.plus(Math.max(5, ttlMinutes), ChronoUnit.MINUTES);

        TreeMap<String, String> vnpParams = new TreeMap<>();
        vnpParams.put("vnp_Version", "2.1.0");
        vnpParams.put("vnp_Command", "pay");
        vnpParams.put("vnp_TmnCode", tmnCode);
        vnpParams.put("vnp_Amount", String.valueOf(Math.max(0L, amountVnd) * 100L));
        vnpParams.put("vnp_CurrCode", "VND");
        vnpParams.put("vnp_TxnRef", txnRef);
        vnpParams.put("vnp_OrderInfo", "Thanh toan don hang " + orderCode);
        vnpParams.put("vnp_OrderType", "other");
        vnpParams.put("vnp_Locale", "vn");
        vnpParams.put("vnp_ReturnUrl", returnUrl);
        vnpParams.put("vnp_IpAddr", StringUtils.hasText(ipAddr) ? ipAddr : "127.0.0.1");
        vnpParams.put("vnp_CreateDate", VNPAY_TIME_FORMAT.format(now));
        vnpParams.put("vnp_ExpireDate", VNPAY_TIME_FORMAT.format(expireAt));

        String hashData = buildCanonicalQuery(vnpParams);
        String secureHash = hmacSignatureService.signHmacSha512(hashData, hmacSecret);
        return payUrl + "?" + hashData + "&vnp_SecureHash=" + secureHash;
    }

    public boolean verifyParams(Map<String, String> params, String hmacSecret) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        String providedHash = params.get("vnp_SecureHash");
        if (!StringUtils.hasText(providedHash)) {
            return false;
        }
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            if ("vnp_SecureHash".equals(key) || "vnp_SecureHashType".equals(key)) {
                continue;
            }
            if (StringUtils.hasText(key) && StringUtils.hasText(val)) {
                sorted.put(key, val);
            }
        }
        String hashData = buildCanonicalQuery(sorted);
        String expectedHash = hmacSignatureService.signHmacSha512(hashData, hmacSecret);
        return MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                providedHash.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    private String buildCanonicalQuery(Map<String, String> sortedParams) {
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (!StringUtils.hasText(entry.getValue())) {
                continue;
            }
            if (!first) {
                sb.append('&');
            }
            sb.append(URLEncoder.encode(entry.getKey(), StandardCharsets.US_ASCII));
            sb.append('=');
            sb.append(URLEncoder.encode(entry.getValue(), StandardCharsets.US_ASCII));
            first = false;
        }
        return sb.toString();
    }
}

