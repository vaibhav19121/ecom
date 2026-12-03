package com.app.ecom.service;

import com.app.ecom.common.exception.ConflictException;
import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.common.response.Paginated;
import com.app.ecom.dto.admin.AdminUserDetailResponse;
import com.app.ecom.dto.admin.AdminUserResponse;
import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.enums.UserStatus;
import com.app.ecom.repository.UserRepository;
import com.app.ecom.security.RefreshTokenService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final Map<Role, String> ROLE_LABELS = Map.of(
        Role.USER, "Customer",
        Role.ADMIN, "Admin",
        Role.SERVICE_STAFF, "Service staff",
        Role.ANALYST, "Analyst"
    );

    private final UserRepository userRepository;
    private final AuditService auditService;
    private final RefreshTokenService refreshTokenService;
    private final UserOrderStats userOrderStats;

    public record Filters(String q, Role role, UserStatus status, String sort, int page, int pageSize) {
    }

    @Transactional(readOnly = true)
    public Paginated<AdminUserResponse> list(Filters filters) {
        String[] sort = parseSort(filters.sort());
        boolean asc = "asc".equals(sort[1]);
        int size = Math.min(MAX_PAGE_SIZE, Math.max(1, filters.pageSize()));
        int page = Math.max(1, filters.page());

        Specification<User> spec = matching(filters);

        // Order count and total spent are computed from orders, so sort those in memory over the filtered set.
        if (sort[0].equals("orderCount") || sort[0].equals("totalSpent")) {
            List<User> all = userRepository.findAll(spec);
            Map<Long, UserOrderStats.Stats> stats = userOrderStats.forUsers(all.stream().map(User::getId).toList());
            List<AdminUserResponse> rows = all.stream().map(u -> toAdmin(u, stats)).sorted((a, b) -> {
                int result = sort[0].equals("orderCount")
                    ? Long.compare(a.orderCount(), b.orderCount())
                    : a.totalSpent().compareTo(b.totalSpent());
                return asc ? result : -result;
            }).toList();
            return Paginated.of(rows, page, size);
        }

        Sort order = Sort.by(asc ? Sort.Direction.ASC : Sort.Direction.DESC, sort[0]).and(Sort.by("id"));
        var result = userRepository.findAll(spec, PageRequest.of(page - 1, size, order));
        Map<Long, UserOrderStats.Stats> stats = userOrderStats.forUsers(result.getContent().stream().map(User::getId).toList());
        return Paginated.from(result, u -> toAdmin(u, stats));
    }

    @Transactional(readOnly = true)
    public AdminUserDetailResponse get(Long userId) {
        return detail(find(userId));
    }

    /**
     * Changes a user's role. Takes effect on the user's next request, because the
     * JWT filter reloads the user (and their role) from the database every time.
     */
    @Transactional
    public AdminUserDetailResponse changeRole(Long targetUserId, Role newRole, User actingAdmin) {
        User target = find(targetUserId);

        if (target.getId().equals(actingAdmin.getId())) {
            throw new ConflictException("You can’t change your own role.");
        }
        if (target.getRole() == newRole) {
            return detail(target);
        }
        if (target.getRole() == Role.ADMIN && userRepository.countByRole(Role.ADMIN) <= 1) {
            throw new ConflictException("At least one admin must remain.");
        }

        Role previous = target.getRole();
        target.setRole(newRole);
        auditService.record(actingAdmin, "user.role", "user", target.getId(),
            "Role changed from " + ROLE_LABELS.get(previous) + " to " + ROLE_LABELS.get(newRole));
        return detail(target);
    }

    /** Deactivating signs the user out everywhere: their refresh tokens are revoked and the JWT filter rejects them. */
    @Transactional
    public AdminUserDetailResponse changeStatus(Long targetUserId, UserStatus status, User actingAdmin) {
        User target = find(targetUserId);

        if (target.getId().equals(actingAdmin.getId())) {
            throw new ConflictException("You can’t deactivate your own account.");
        }
        UserStatus current = target.isActive() ? UserStatus.ACTIVE : UserStatus.INACTIVE;
        if (current == status) {
            return detail(target);
        }

        target.setStatus(status);
        if (status == UserStatus.INACTIVE) {
            refreshTokenService.revokeAll(target);
        }
        auditService.record(actingAdmin, "user.status", "user", target.getId(),
            status == UserStatus.ACTIVE ? "Reactivated account" : "Deactivated account");
        return detail(target);
    }

    private User find(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    private AdminUserDetailResponse detail(User user) {
        AdminUserResponse admin = toAdmin(user, userOrderStats.forUsers(List.of(user.getId())));
        return AdminUserDetailResponse.of(
            admin,
            userOrderStats.recentOrders(user.getId()),
            auditService.forTarget("user", user.getId())
        );
    }

    private static AdminUserResponse toAdmin(User user, Map<Long, UserOrderStats.Stats> stats) {
        UserOrderStats.Stats s = stats.getOrDefault(user.getId(), UserOrderStats.Stats.EMPTY);
        return AdminUserResponse.from(user, s.orderCount(), s.totalSpent());
    }

    private static Specification<User> matching(Filters f) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (f.q() != null && !f.q().isBlank()) {
                String like = "%" + f.q().trim().toLowerCase() + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("name")), like),
                    cb.like(cb.lower(root.get("email")), like),
                    cb.like(cb.lower(cb.coalesce(root.get("phone"), "")), like)
                ));
            }
            if (f.role() != null) {
                predicates.add(cb.equal(root.get("role"), f.role()));
            }
            if (f.status() == UserStatus.ACTIVE) {
                predicates.add(cb.or(cb.isNull(root.get("status")), cb.equal(root.get("status"), UserStatus.ACTIVE)));
            } else if (f.status() == UserStatus.INACTIVE) {
                predicates.add(cb.equal(root.get("status"), UserStatus.INACTIVE));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** "field:dir" → [field, dir], falling back to newest first. */
    private static String[] parseSort(String value) {
        List<String> allowed = List.of("name", "createdAt", "totalSpent", "orderCount");
        String[] parts = value == null ? new String[0] : value.split(":");
        if (parts.length == 0 || !allowed.contains(parts[0])) {
            return new String[]{"createdAt", "desc"};
        }
        return new String[]{parts[0], parts.length > 1 && parts[1].equals("asc") ? "asc" : "desc"};
    }

}
