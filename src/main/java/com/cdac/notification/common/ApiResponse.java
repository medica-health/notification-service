package com.cdac.notification.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;

/** The response envelope every MediCare service returns: {@code { success, message, data, timestamp }}. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(boolean success, String message, T data, Instant timestamp) {

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data, Instant.now());
    }

    public static <T> ApiResponse<T> error(String message, T details) {
        return new ApiResponse<>(false, message, details, Instant.now());
    }
}
