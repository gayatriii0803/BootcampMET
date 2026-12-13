package com.team9.appointment.service;

import com.team9.appointment.dto.admin.AuditLogDto;
import com.team9.appointment.entity.AuditLog;
import com.team9.appointment.repository.AuditLogRepository;
import com.team9.appointment.security.CustomUserDetails;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void log(
            CustomUserDetails actor,
            String actionType,
            String entityType,
            Long entityId,
            String recordReference,
            String details
    ) {
        if (actor != null) {
            log(
                    actor.getId(),
                    actor.getUsername(),
                    actor.getRole() != null ? actor.getRole().name() : null,
                    actionType,
                    entityType,
                    entityId,
                    recordReference,
                    details
            );
        } else {
            logSystem(actionType, entityType, entityId, recordReference, details);
        }
    }

    @Transactional
    public void log(
            Long actorUserId,
            String actorEmail,
            String actorRole,
            String actionType,
            String entityType,
            Long entityId,
            String recordReference,
            String details
    ) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setActorEmail(actorEmail);
        entry.setActorRole(actorRole);
        entry.setActionType(actionType);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setRecordReference(recordReference);
        entry.setDetails(sanitize(details));
        auditLogRepository.save(entry);
    }

    @Transactional
    public void logSystem(
            String actionType,
            String entityType,
            Long entityId,
            String recordReference,
            String details
    ) {
        log(null, "SYSTEM", "SYSTEM", actionType, entityType, entityId, recordReference, details);
    }

    @Transactional(readOnly = true)
    public List<AuditLogDto> searchLogs(
            LocalDate startDate,
            LocalDate endDate,
            Long userId,
            String actionType,
            String query
    ) {
        LocalDateTime startDt = startDate != null ? startDate.atStartOfDay() : null;
        LocalDateTime endDt = endDate != null ? endDate.atTime(LocalTime.MAX) : null;
        String cleanAction = actionType != null && !actionType.isBlank() ? actionType.trim() : null;
        String cleanQ = query != null && !query.isBlank() ? query.trim() : null;

        return auditLogRepository.searchLogs(startDt, endDt, userId, cleanAction, cleanQ)
                .stream()
                .map(this::toDto)
                .toList();
    }

    private String sanitize(String raw) {
        if (raw == null) return null;
        String clean = raw.trim();
        return clean.length() > 490 ? clean.substring(0, 490) + "..." : clean;
    }

    private AuditLogDto toDto(AuditLog a) {
        AuditLogDto dto = new AuditLogDto();
        dto.setId(a.getId());
        dto.setActorUserId(a.getActorUserId());
        dto.setActorEmail(a.getActorEmail());
        dto.setActorRole(a.getActorRole());
        dto.setActionType(a.getActionType());
        dto.setEntityType(a.getEntityType());
        dto.setEntityId(a.getEntityId());
        dto.setRecordReference(a.getRecordReference());
        dto.setDetails(a.getDetails());
        dto.setCreatedAt(a.getCreatedAt());
        return dto;
    }
}
