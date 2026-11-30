package com.app.ecom.dto;

import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;

import java.time.LocalDateTime;

/** Safe public view of a user. Never expose the User entity directly: it contains the password hash. */
public record UserResponse(
    Long id,
    String name,
    String email,
    Role role,
    LocalDateTime createdAt
) {

    public static UserResponse from(User user) {
        return new UserResponse(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole(),
            user.getCreatedAt()
        );
    }
}
