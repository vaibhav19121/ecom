package com.app.ecom.config;

import com.app.ecom.entity.User;
import com.app.ecom.enums.Role;
import com.app.ecom.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first admin on startup from ADMIN_EMAIL / ADMIN_PASSWORD, because
 * self-registration only ever creates customers. Does nothing when they aren't set.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.admin.email:}")
    private String email;

    @Value("${app.admin.password:}")
    private String password;

    @Value("${app.admin.name:Administrator}")
    private String name;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        if (email.isBlank() || password.isBlank()) {
            return;
        }

        userRepository.findByEmail(email).ifPresentOrElse(
            existing -> {
                if (existing.getRole() != Role.ADMIN) {
                    // Don't auto-promote: someone else may have registered this email first.
                    log.warn("Bootstrap admin email {} belongs to an existing non-admin account; "
                        + "not promoting it. Promote it manually if it is yours.", email);
                }
            },
            () -> {
                if (password.length() < 12) {
                    log.warn("ADMIN_PASSWORD must be at least 12 characters; bootstrap admin not created.");
                    return;
                }
                User admin = new User();
                admin.setName(name);
                admin.setEmail(email);
                admin.setPassword(passwordEncoder.encode(password));
                admin.setRole(Role.ADMIN);
                userRepository.save(admin);
                log.info("Created bootstrap admin account {}", email);
            }
        );
    }
}
