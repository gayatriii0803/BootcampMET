package com.team9.appointment.repository;

import com.team9.appointment.entity.Appointment;
import com.team9.appointment.entity.enums.AppointmentStatus;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    boolean existsByBookingReference(String bookingReference);

    boolean existsByCustomerIdAndTimeSlotIdAndStatusIn(
            Long customerId,
            Long timeSlotId,
            List<AppointmentStatus> statuses
    );

    @Query("""
        SELECT COUNT(a) > 0 FROM Appointment a
        JOIN a.timeSlot s
        WHERE a.customer.id = :customerId
          AND s.slotDate = :slotDate
          AND a.status IN :activeStatuses
          AND s.startTime < :endTime
          AND s.endTime > :startTime
        """)
    boolean existsCustomerTimeOverlap(
            @Param("customerId") Long customerId,
            @Param("slotDate") LocalDate slotDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("activeStatuses") List<AppointmentStatus> activeStatuses
    );

    @Query("""
        SELECT COUNT(a) > 0 FROM Appointment a
        JOIN a.timeSlot s
        WHERE a.customer.id = :customerId
          AND s.slotDate = :slotDate
          AND a.status IN :activeStatuses
          AND s.startTime < :endTime
          AND s.endTime > :startTime
          AND a.id <> :excludeAppointmentId
        """)
    boolean existsCustomerTimeOverlapExcludingAppointment(
            @Param("customerId") Long customerId,
            @Param("slotDate") LocalDate slotDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("activeStatuses") List<AppointmentStatus> activeStatuses,
            @Param("excludeAppointmentId") Long excludeAppointmentId
    );

    @Query("""
        SELECT COALESCE(MAX(a.tokenNumber), 0) FROM Appointment a
        JOIN a.timeSlot s
        WHERE a.provider.id = :providerId
          AND s.slotDate = :slotDate
        """)
    int findMaxTokenNumberForProviderAndDate(
            @Param("providerId") Long providerId,
            @Param("slotDate") LocalDate slotDate
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE a.id = :id
        """)
    Optional<Appointment> findByIdWithDetails(@Param("id") Long id);

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE UPPER(a.bookingReference) = UPPER(:bookingReference)
        """)
    Optional<Appointment> findByBookingReferenceWithDetails(@Param("bookingReference") String bookingReference);

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.timeSlot s
        WHERE s.slotDate BETWEEN :fromDate AND :toDate
        """)
    List<Appointment> findBySlotDateBetween(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE c.id = :customerId
          AND (:status IS NULL OR a.status = :status)
        ORDER BY s.slotDate DESC, s.startTime DESC, a.createdAt DESC
        """)
    List<Appointment> findByCustomerIdWithDetails(
            @Param("customerId") Long customerId,
            @Param("status") AppointmentStatus status
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE p.id = :providerId
          AND (:slotDate IS NULL OR s.slotDate = :slotDate)
          AND (:status IS NULL OR a.status = :status)
        ORDER BY s.slotDate ASC, s.startTime ASC, a.tokenNumber ASC
        """)
    List<Appointment> findByProviderIdWithDetails(
            @Param("providerId") Long providerId,
            @Param("slotDate") LocalDate slotDate,
            @Param("status") AppointmentStatus status
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE c.id = :customerId
          AND a.status IN :activeStatuses
        ORDER BY s.slotDate ASC, s.startTime ASC, a.tokenNumber ASC
        """)
    List<Appointment> findActiveByCustomerIdWithDetails(
            @Param("customerId") Long customerId,
            @Param("activeStatuses") List<AppointmentStatus> activeStatuses
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE p.id = :providerId
          AND s.slotDate = :slotDate
          AND a.status IN :statuses
        ORDER BY s.startTime ASC, a.tokenNumber ASC
        """)
    List<Appointment> findByProviderAndDateAndStatusIn(
            @Param("providerId") Long providerId,
            @Param("slotDate") LocalDate slotDate,
            @Param("statuses") List<AppointmentStatus> statuses
    );

    boolean existsByProviderIdAndTimeSlotSlotDateAndStatusAndIdNot(
            Long providerId,
            LocalDate slotDate,
            AppointmentStatus status,
            Long id
    );

    long countByStatus(AppointmentStatus status);

    long countByStatusIn(List<AppointmentStatus> statuses);

    long countByProviderId(Long providerId);

    long countByProviderIdAndStatus(Long providerId, AppointmentStatus status);

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE a.status = 'BOOKED'
          AND s.slotDate BETWEEN :fromDate AND :toDate
        """)
    List<Appointment> findUpcomingBookedForReminder(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        ORDER BY s.slotDate DESC, s.startTime DESC, a.createdAt DESC
        """)
    List<Appointment> findAllWithDetails();

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE s.slotDate = :slotDate
          AND a.status IN :activeStatuses
        ORDER BY p.id ASC, s.startTime ASC, a.tokenNumber ASC
        """)
    List<Appointment> findAllActiveByDate(
            @Param("slotDate") LocalDate slotDate,
            @Param("activeStatuses") List<AppointmentStatus> activeStatuses
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE a.qrToken = :qrToken
        """)
    Optional<Appointment> findByQrTokenWithDetails(@Param("qrToken") String qrToken);

    @Query("""
        SELECT a FROM Appointment a
        WHERE a.provider.id = :providerId
          AND a.status = 'COMPLETED'
          AND a.startedAt IS NOT NULL
          AND a.completedAt IS NOT NULL
        ORDER BY a.completedAt DESC
        """)
    List<Appointment> findRecentCompletedWithDurationByProvider(
            @Param("providerId") Long providerId,
            Pageable pageable
    );

    @Query("""
        SELECT COUNT(a) FROM Appointment a
        JOIN a.timeSlot s
        WHERE a.provider.id = :providerId
          AND s.slotDate = :slotDate
          AND a.status IN :statuses
        """)
    long countByProviderAndDateAndStatusIn(
            @Param("providerId") Long providerId,
            @Param("slotDate") LocalDate slotDate,
            @Param("statuses") List<AppointmentStatus> statuses
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE p.id = :providerId
          AND s.slotDate BETWEEN :fromDate AND :toDate
        ORDER BY s.slotDate ASC, s.startTime ASC, a.tokenNumber ASC
        """)
    List<Appointment> findByProviderAndDateBetweenWithDetails(
            @Param("providerId") Long providerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    @Query("""
        SELECT a FROM Appointment a
        JOIN FETCH a.customer c
        JOIN FETCH a.provider p
        JOIN FETCH p.user pu
        JOIN FETCH a.timeSlot s
        WHERE s.slotDate = :slotDate
        ORDER BY p.id ASC, s.startTime ASC, a.tokenNumber ASC
        """)
    List<Appointment> findAllBySlotDateWithDetails(@Param("slotDate") LocalDate slotDate);

    List<Appointment> findByQrTokenIsNull();
}
