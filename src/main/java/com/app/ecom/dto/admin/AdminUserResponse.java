package com.app.ecom.dto.admin;

import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.enums.UserStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Admin view of a user. Never includes password hashes, tokens or other credentials. */
public record AdminUserResponse(
    String id,
    String name,
    String email,
    String phone,
    Role role,
    LocalDateTime createdAt,
    UserStatus status,
    LocalDateTime lastLoginAt,
    long orderCount,
    BigDecimal totalSpent
) {

    public static AdminUserResponse from(User user, long orderCount, BigDecimal totalSpent) {
        return new AdminUserResponse(
            String.valueOf(user.getId()),
            user.getName(),
            user.getEmail(),
            user.getPhone(),
            user.getRole(),
            user.getCreatedAt(),
            user.isActive() ? UserStatus.ACTIVE : UserStatus.INACTIVE,
            user.getLastLoginAt(),
            orderCount,
            totalSpent
        );
    }
}
