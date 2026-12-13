package com.team9.appointment.repository;

import com.team9.appointment.entity.TimeSlot;
import com.team9.appointment.entity.enums.SlotStatus;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long> {

    List<TimeSlot> findByProviderIdAndSlotDateOrderByStartTimeAsc(Long providerId, LocalDate slotDate);

    List<TimeSlot> findByProviderIdAndSlotDateGreaterThanEqualOrderBySlotDateAscStartTimeAsc(
            Long providerId,
            LocalDate fromDate
    );

    List<TimeSlot> findByProviderIdAndSlotDateBetweenOrderBySlotDateAscStartTimeAsc(
            Long providerId,
            LocalDate fromDate,
            LocalDate toDate
    );

    @Query("""
        SELECT s FROM TimeSlot s
        JOIN FETCH s.provider p
        JOIN FETCH p.user u
        WHERE s.id = :slotId
        """)
    Optional<TimeSlot> findByIdWithProvider(@Param("slotId") Long slotId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM TimeSlot s JOIN FETCH s.provider p JOIN FETCH p.user u WHERE s.id = :slotId")
    Optional<TimeSlot> findByIdForUpdate(@Param("slotId") Long slotId);

    @Query("""
        SELECT COUNT(s) > 0 FROM TimeSlot s
        WHERE s.provider.id = :providerId
          AND s.slotDate = :slotDate
          AND s.startTime < :endTime
          AND s.endTime > :startTime
        """)
    boolean existsOverlappingSlot(
            @Param("providerId") Long providerId,
            @Param("slotDate") LocalDate slotDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime
    );

    long countByProviderIdAndSlotDateGreaterThanEqualAndStatus(
            Long providerId,
            LocalDate fromDate,
            SlotStatus status
    );
}
