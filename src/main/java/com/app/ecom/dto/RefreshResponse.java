package com.app.ecom.dto;

public record RefreshResponse(
    String accessToken,
    String tokenType
) {
}
