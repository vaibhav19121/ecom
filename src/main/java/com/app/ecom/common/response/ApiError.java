package com.app.ecom.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;

/**
 * Error body for every failed /api request, matching the storefront's ApiErrorBody:
 * a human-readable message, an optional machine-readable code, and optional
 * per-field messages for form validation.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String message, String code, Map<String, String> fieldErrors) {

    public static ApiError of(String message) {
        return new ApiError(message, null, null);
    }

    public static ApiError of(String message, String code) {
        return new ApiError(message, code, null);
    }
}
