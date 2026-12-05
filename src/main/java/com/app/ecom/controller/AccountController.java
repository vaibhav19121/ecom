package com.app.ecom.controller;

import com.app.ecom.dto.UpdateProfileRequest;
import com.app.ecom.dto.UserResponse;
import com.app.ecom.entity.User;
import com.app.ecom.repository.UserRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Account", description = "The signed-in customer's profile")
@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class AccountController {

    private final UserRepository userRepository;

    @GetMapping
    public ResponseEntity<UserResponse> me(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(UserResponse.from(user));
    }

    @PatchMapping
    @Transactional
    public ResponseEntity<UserResponse> update(
        @AuthenticationPrincipal User principal,
        @Valid @RequestBody UpdateProfileRequest request
    ) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        user.setName(request.name().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        return ResponseEntity.ok(UserResponse.from(user));
    }
}
