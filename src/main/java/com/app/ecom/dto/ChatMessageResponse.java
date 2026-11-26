package com.app.ecom.dto;

import java.time.LocalDateTime;
import java.util.UUID;

public record ChatMessageResponse(
        UUID id,
        String role,
        String content,
        String status,
        LocalDateTime createdAt
) {}
