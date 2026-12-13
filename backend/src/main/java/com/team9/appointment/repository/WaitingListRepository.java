package com.team9.appointment.repository;

import com.team9.appointment.entity.WaitingList;
import com.team9.appointment.entity.enums.WaitingListStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WaitingListRepository extends JpaRepository<WaitingList, Long> {

    boolean existsByCustomerIdAndProviderIdAndDesiredDateAndStatusIn(
            Long customerId,
            Long providerId,
            LocalDate desiredDate,
            List<WaitingListStatus> statuses
    );

    @Query("""
        SELECT w FROM WaitingList w
        JOIN FETCH w.provider p
        JOIN FETCH p.user pu
        LEFT JOIN FETCH w.timeSlot s
        LEFT JOIN FETCH w.offeredSlot os
        WHERE w.customer.id = :customerId
        ORDER BY w.createdAt DESC
        """)
    List<WaitingList> findByCustomerIdWithDetails(@Param("customerId") Long customerId);

    @Query("""
        SELECT w FROM WaitingList w
        JOIN FETCH w.customer c
        JOIN FETCH w.provider p
        JOIN FETCH p.user pu
        LEFT JOIN FETCH w.timeSlot s
        LEFT JOIN FETCH w.offeredSlot os
        WHERE (:status IS NULL OR w.status = :status)
        ORDER BY w.createdAt DESC
        """)
    List<WaitingList> findAllWithDetails(@Param("status") WaitingListStatus status);

    @Query("""
        SELECT w FROM WaitingList w
        JOIN FETCH w.customer c
        JOIN FETCH w.provider p
        JOIN FETCH p.user pu
        LEFT JOIN FETCH w.timeSlot s
        LEFT JOIN FETCH w.offeredSlot os
        WHERE w.id = :id
        """)
    Optional<WaitingList> findByIdWithDetails(@Param("id") Long id);

    @Query("""
        SELECT w FROM WaitingList w
        JOIN FETCH w.customer c
        JOIN FETCH w.provider p
        LEFT JOIN FETCH w.timeSlot s
        WHERE p.id = :providerId
          AND w.desiredDate = :desiredDate
          AND w.status = 'WAITING'
          AND (w.timeSlot IS NULL OR w.timeSlot.id = :timeSlotId)
        ORDER BY w.priorityOrder ASC, w.createdAt ASC
        """)
    List<WaitingList> findNextEligibleWaiters(
            @Param("providerId") Long providerId,
            @Param("desiredDate") LocalDate desiredDate,
            @Param("timeSlotId") Long timeSlotId
    );

    @Query("""
        SELECT COUNT(w) > 0 FROM WaitingList w
        WHERE w.offeredSlot.id = :slotId
          AND w.status = 'NOTIFIED'
          AND (w.offerExpiresAt IS NULL OR w.offerExpiresAt > :now)
        """)
    boolean existsActiveOfferForSlot(@Param("slotId") Long slotId, @Param("now") LocalDateTime now);

    @Query("""
        SELECT w FROM WaitingList w
        JOIN FETCH w.customer c
        JOIN FETCH w.provider p
        JOIN FETCH p.user pu
        LEFT JOIN FETCH w.offeredSlot os
        WHERE w.status = 'NOTIFIED'
          AND w.offerExpiresAt IS NOT NULL
          AND w.offerExpiresAt < :now
        """)
    List<WaitingList> findExpiredOffers(@Param("now") LocalDateTime now);

    @Query("""
        SELECT w FROM WaitingList w
        WHERE w.provider.id = :providerId
          AND w.desiredDate = :desiredDate
          AND w.status IN ('WAITING', 'NOTIFIED')
        ORDER BY w.priorityOrder ASC, w.createdAt ASC
        """)
    List<WaitingList> findActiveQueueForProviderAndDate(
            @Param("providerId") Long providerId,
            @Param("desiredDate") LocalDate desiredDate
    );

    List<WaitingList> findByCustomerIdAndProviderIdAndDesiredDateAndStatusIn(
            Long customerId,
            Long providerId,
            LocalDate desiredDate,
            List<WaitingListStatus> statuses
    );

    long countByStatus(WaitingListStatus status);
}
