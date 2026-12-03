package com.app.ecom.service;

import com.app.ecom.dto.admin.AuditEntryResponse;
import com.app.ecom.entity.AuditLog;
import com.app.ecom.entity.User;
import com.app.ecom.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Writes and reads the audit trail of administrative changes. */
@Service
@RequiredArgsConstructor
public class AuditService {

    private static final int HISTORY_LIMIT = 50;

    private final AuditLogRepository auditLogRepository;

    /** Joins the caller's transaction, so the entry is only kept if the change itself commits. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(User actor, String action, String targetType, Object targetId, String summary) {
        auditLogRepository.save(new AuditLog(actor, action, targetType, String.valueOf(targetId), summary));
    }

    @Transactional(readOnly = true)
    public List<AuditEntryResponse> forTarget(String targetType, Object targetId) {
        return auditLogRepository
            .findByTargetTypeAndTargetIdOrderByAtDesc(targetType, String.valueOf(targetId), PageRequest.of(0, HISTORY_LIMIT))
            .stream()
            .map(AuditEntryResponse::from)
            .toList();
    }
}
