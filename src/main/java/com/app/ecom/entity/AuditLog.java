package com.app.ecom.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Append-only record of an administrative change: who did what to which record.
 * The actor's name is copied in so the entry still reads correctly if they are renamed.
 */
@Entity
@Table(
    name = "audit_log",
    indexes = @Index(name = "idx_audit_target", columnList = "targetType, targetId, at")
)
@Getter
@NoArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Instant at;

    private Long actorId;

    @Column(nullable = false, length = 100)
    private String actorName;

    /** Dotted action name, e.g. "user.role", "order.status". */
    @Column(nullable = false, length = 50)
    private String action;

    /** "user", "product", "order" or "appointment". */
    @Column(nullable = false, length = 20)
    private String targetType;

    @Column(nullable = false, length = 80)
    private String targetId;

    @Column(nullable = false, length = 500)
    private String summary;

    public AuditLog(User actor, String action, String targetType, String targetId, String summary) {
        this.at = Instant.now();
        this.actorId = actor == null ? null : actor.getId();
        this.actorName = actor == null ? "System" : actor.getName();
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.summary = summary;
    }
}
