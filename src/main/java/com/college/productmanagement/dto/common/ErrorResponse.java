package com.college.productmanagement.dto.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors,
        List<String> details
) {
    public static ErrorResponse of(int status, String error, String message, String path) {
        return new ErrorResponse(LocalDateTime.now(), status, error, message, path, null, null);
    }

    public static ErrorResponse ofFieldErrors(
            int status, String error, String message, String path, Map<String, String> fieldErrors
    ) {
        return new ErrorResponse(LocalDateTime.now(), status, error, message, path, fieldErrors, null);
    }

    public static ErrorResponse ofDetails(
            int status, String error, String message, String path, List<String> details
    ) {
        return new ErrorResponse(LocalDateTime.now(), status, error, message, path, null, details);
    }
}
