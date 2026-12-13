package com.team9.appointment.repository;

import com.team9.appointment.entity.Notification;
import com.team9.appointment.entity.enums.NotificationType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndIsReadFalse(Long userId);

    boolean existsByUserIdAndTypeAndReferenceId(Long userId, NotificationType type, Long referenceId);
}
