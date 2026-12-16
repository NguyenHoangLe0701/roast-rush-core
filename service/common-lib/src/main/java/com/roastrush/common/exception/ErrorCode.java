package com.roastrush.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Contract for business and infrastructure error codes across microservices.
 */
public interface ErrorCode {

    String getCode();

    String getMessage();

    HttpStatus getHttpStatus();
}

