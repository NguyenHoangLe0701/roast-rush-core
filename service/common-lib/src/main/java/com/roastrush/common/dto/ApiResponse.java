package com.roastrush.common.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.slf4j.MDC;

import java.time.Instant;

/**
 * Standard API response wrapper synchronized with Frontend ApiResponse<T>.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    boolean success;
    String code;
    String errorCode;
    String message;
    T data;
    String timestamp;
    String traceId;

    public static <T> ApiResponse<T> ok(T data) {
        return ok("Success", data);
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return ApiResponse.<T>builder()
                .success(true)
                .code("SUCCESS")
                .message(message)
                .data(data)
                .timestamp(Instant.now().toString())
                .traceId(MDC.get("traceId"))
                .build();
    }

    public static <T> ApiResponse<T> error(String errorCode, String message) {
        return ApiResponse.<T>builder()
                .success(false)
                .code(errorCode)
                .errorCode(errorCode)
                .message(message)
                .timestamp(Instant.now().toString())
                .traceId(MDC.get("traceId"))
                .build();
    }

    public static <T> ApiResponse<T> error(String errorCode, String message, T details) {
        return ApiResponse.<T>builder()
                .success(false)
                .code(errorCode)
                .errorCode(errorCode)
                .message(message)
                .data(details)
                .timestamp(Instant.now().toString())
                .traceId(MDC.get("traceId"))
                .build();
    }
}

