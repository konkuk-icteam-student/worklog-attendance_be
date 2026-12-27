package com.better.CommuteMate.global.response;

public record Response<T>(boolean isSuccess, String message, T details) {
    public static <T> Response<T> of(boolean isSuccess, String message, T details) {
        return new Response<>(isSuccess, message, details);
    }
}
