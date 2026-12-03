package com.app.ecom.dto;

/** Body of a successful login or registration. The refresh token travels in an HttpOnly cookie, never here. */
public record AuthResponse(
    UserResponse user,
    String accessToken,
    String tokenType
) {
}
