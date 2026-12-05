package com.app.ecom.dto.admin;

import com.app.ecom.enums.Role;
import com.app.ecom.enums.UserStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record AdminUserDetailResponse(
    String id,
    String name,
    String email,
    String phone,
    Role role,
    LocalDateTime createdAt,
    UserStatus status,
    LocalDateTime lastLoginAt,
    long orderCount,
    BigDecimal totalSpent,
    List<?> recentOrders,
    List<AuditEntryResponse> audit
) {

    public static AdminUserDetailResponse of(AdminUserResponse u, List<?> recentOrders, List<AuditEntryResponse> audit) {
        return new AdminUserDetailResponse(
            u.id(), u.name(), u.email(), u.phone(), u.role(), u.createdAt(), u.status(), u.lastLoginAt(),
            u.orderCount(), u.totalSpent(), recentOrders, audit
        );
    }
}
