package com.app.ecom.service;

import com.app.ecom.common.exception.ResourceNotFoundException;
import com.app.ecom.dto.PageResponse;
import com.app.ecom.dto.UserResponse;
import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserAdminService {

    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(Role role, int page, int size) {
        PageRequest pageRequest = PageRequest.of(
            Math.max(0, page),
            Math.min(MAX_PAGE_SIZE, Math.max(1, size)),
            Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"))
        );

        return PageResponse.from(
            (role == null
                ? userRepository.findAll(pageRequest)
                : userRepository.findByRole(role, pageRequest)
            ).map(UserResponse::from)
        );
    }

    /**
     * Changes a user's role. Takes effect on the user's next request, because the
     * JWT filter reloads the user (and their role) from the database every time.
     */
    @Transactional
    public UserResponse changeRole(Long targetUserId, Role newRole, User actingAdmin) {

        User target = userRepository.findById(targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (target.getId().equals(actingAdmin.getId()) && newRole != Role.ADMIN) {
            throw new IllegalArgumentException("You can’t remove your own admin role.");
        }

        if (target.getRole() == Role.ADMIN && newRole != Role.ADMIN
            && userRepository.countByRole(Role.ADMIN) <= 1) {
            throw new IllegalArgumentException("At least one admin must remain.");
        }

        target.setRole(newRole);
        return UserResponse.from(target);
    }
}
