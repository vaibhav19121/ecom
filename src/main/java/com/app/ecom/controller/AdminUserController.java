package com.app.ecom.controller;

import com.app.ecom.dto.PageResponse;
import com.app.ecom.dto.UpdateRoleRequest;
import com.app.ecom.dto.UserResponse;
import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.service.UserAdminService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** User management for admins. Also protected by the /api/admin/** rule in SecurityConfig. */
@Tag(name = "Admin – Users", description = "User and role management (ADMIN only)")
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminUserController {

    private final UserAdminService userAdminService;

    @GetMapping
    public ResponseEntity<PageResponse<UserResponse>> list(
        @RequestParam(required = false) Role role,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(userAdminService.list(role, page, size));
    }

    @PatchMapping("/{userId}/role")
    public ResponseEntity<UserResponse> changeRole(
        @PathVariable Long userId,
        @Valid @RequestBody UpdateRoleRequest request,
        @AuthenticationPrincipal User admin
    ) {
        return ResponseEntity.ok(userAdminService.changeRole(userId, request.role(), admin));
    }
}
