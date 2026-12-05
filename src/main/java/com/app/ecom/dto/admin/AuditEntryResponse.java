package com.app.ecom.dto.admin;

import com.app.ecom.entity.AuditLog;

import java.time.Instant;

public record AuditEntryResponse(
    String id,
    Instant at,
    String actorId,
    String actorName,
    String action,
    String targetType,
    String targetId,
    String summary
) {

    public static AuditEntryResponse from(AuditLog log) {
        return new AuditEntryResponse(
            String.valueOf(log.getId()),
            log.getAt(),
            log.getActorId() == null ? null : String.valueOf(log.getActorId()),
            log.getActorName(),
            log.getAction(),
            log.getTargetType(),
            log.getTargetId(),
            log.getSummary()
        );
    }
}
