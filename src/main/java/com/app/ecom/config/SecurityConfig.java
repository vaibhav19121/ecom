package com.app.ecom.config;

import com.app.ecom.enums.Role;
import com.app.ecom.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public AuthenticationProvider authenticationProvider(
        UserDetailsService userDetailsService,
        PasswordEncoder passwordEncoder
    ) {
        DaoAuthenticationProvider provider =
            new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder);

        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
        AuthenticationConfiguration configuration
    ) throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        AuthenticationProvider authenticationProvider
    ) throws Exception {

        return http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )
            .authenticationProvider(authenticationProvider)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/api/auth/**"
                ).permitAll()
                // Storefront chat works for guests too; signed-in users get their own orders and appointments.
                .requestMatchers(HttpMethod.POST, "/api/chat/sessions", "/api/chat/sessions/*/messages",
                    "/api/chat/sessions/*/messages/stream").permitAll()
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/products", "/api/products/**",
                    "/api/service-types", "/api/service-centers", "/api/service-centers/**"
                ).permitAll()
                // Swagger UI and OpenAPI spec (turned off entirely with SWAGGER_ENABLED=false).
                .requestMatchers(
                    "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**"
                ).permitAll()
                // Back office. Same rules as the storefront's admin-nav.ts.
                .requestMatchers("/api/admin/appointments", "/api/admin/appointments/**")
                    .hasAnyRole(Role.ADMIN.name(), Role.SERVICE_STAFF.name())
                .requestMatchers("/api/admin/analytics", "/api/admin/analytics/**")
                    .hasAnyRole(Role.ADMIN.name(), Role.ANALYST.name())
                .requestMatchers("/api/admin/**").hasRole(Role.ADMIN.name())
                // Catalogue writes (create/update/delete products) are admin-only too.
                .requestMatchers("/api/products", "/api/products/**").hasRole(Role.ADMIN.name())
                .anyRequest().authenticated()
            )
            // Not signed in → 401 (so clients know to refresh / log in); signed in but wrong role → 403.
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
            )
            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            )
            .build();
    }
}
