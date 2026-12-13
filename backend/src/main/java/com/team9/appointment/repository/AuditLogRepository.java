package com.team9.appointment.repository;

import com.team9.appointment.entity.AuditLog;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
        SELECT a FROM AuditLog a
        WHERE (:startDt IS NULL OR a.createdAt >= :startDt)
          AND (:endDt IS NULL OR a.createdAt <= :endDt)
          AND (:userId IS NULL OR a.actorUserId = :userId)
          AND (:actionType IS NULL OR UPPER(a.actionType) = UPPER(:actionType))
          AND (:q IS NULL OR LOWER(COALESCE(a.actorEmail, '')) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(COALESCE(a.recordReference, '')) LIKE LOWER(CONCAT('%', :q, '%'))
               OR LOWER(COALESCE(a.details, '')) LIKE LOWER(CONCAT('%', :q, '%')))
        ORDER BY a.createdAt DESC
        """)
    List<AuditLog> searchLogs(
            @Param("startDt") LocalDateTime startDt,
            @Param("endDt") LocalDateTime endDt,
            @Param("userId") Long userId,
            @Param("actionType") String actionType,
            @Param("q") String q
    );
}
