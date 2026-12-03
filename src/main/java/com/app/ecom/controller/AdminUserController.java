package com.app.ecom.controller;

import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.UpdateRoleRequest;
import com.app.ecom.dto.admin.AdminUserDetailResponse;
import com.app.ecom.dto.admin.AdminUserResponse;
import com.app.ecom.dto.admin.UpdateUserStatusRequest;
import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.enums.UserStatus;
import com.app.ecom.service.UserAdminService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

    /** Examples: ?q=priya, ?role=service_staff&status=inactive, ?sort=totalSpent:desc&page=2&pageSize=20 */
    @GetMapping
    public ResponseEntity<Paginated<AdminUserResponse>> list(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String role,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String sort,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int pageSize
    ) {
        var filters = new UserAdminService.Filters(
            q,
            role == null || role.isBlank() ? null : Role.fromValue(role),
            status == null || status.isBlank() ? null : UserStatus.fromValue(status),
            sort,
            page,
            pageSize
        );
        return ResponseEntity.ok(userAdminService.list(filters));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminUserDetailResponse> get(@PathVariable Long userId) {
        return ResponseEntity.ok(userAdminService.get(userId));
    }

    @PatchMapping("/{userId}/role")
    public ResponseEntity<AdminUserDetailResponse> changeRole(
        @PathVariable Long userId,
        @Valid @RequestBody UpdateRoleRequest request,
        @AuthenticationPrincipal User admin
    ) {
        return ResponseEntity.ok(userAdminService.changeRole(userId, request.role(), admin));
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<AdminUserDetailResponse> changeStatus(
        @PathVariable Long userId,
        @Valid @RequestBody UpdateUserStatusRequest request,
        @AuthenticationPrincipal User admin
    ) {
        return ResponseEntity.ok(userAdminService.changeStatus(userId, request.status(), admin));
    }
}
