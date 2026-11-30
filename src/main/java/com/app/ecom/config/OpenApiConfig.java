package com.app.ecom.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger / OpenAPI setup.
 * UI: /swagger-ui.html  ·  JSON spec: /v3/api-docs
 * <p>
 * To call protected endpoints: POST /api/auth/login, copy "accessToken",
 * click "Authorize" and paste it (without the "Bearer " prefix).
 * Public endpoints override the global requirement with {@code @SecurityRequirements()}.
 */
@Configuration
@OpenAPIDefinition(
    info = @Info(
        title = "Ecom API",
        version = "v1",
        description = "EV parts storefront, auth and PDF chat API."
    ),
    security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
)
@SecurityScheme(
    name = OpenApiConfig.BEARER_AUTH,
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    description = "Access token from /api/auth/login (valid 1 hour)."
)
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";
}
