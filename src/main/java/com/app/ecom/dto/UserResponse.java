package com.app.ecom.dto;

import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;

import java.time.LocalDateTime;

/**
 * Safe public view of a user, matching the storefront's User type. Never expose the
 * User entity directly: it contains the password hash. The id is a string because the
 * storefront treats every id as an opaque string.
 */
public record UserResponse(
    String id,
    String name,
    String email,
    String phone,
    Role role,
    LocalDateTime createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
            String.valueOf(user.getId()),
            user.getName(),
            user.getEmail(),
            user.getPhone(),
            user.getRole(),
            user.getCreatedAt()
        );
    }
}
