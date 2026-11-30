package com.app.ecom.dto;

import com.app.ecom.enums.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateRoleRequest(
    @NotNull(message = "Role is required")
    Role role
) {
}
