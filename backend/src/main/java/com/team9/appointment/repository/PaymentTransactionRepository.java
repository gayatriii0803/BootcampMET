package com.team9.appointment.repository;

import com.team9.appointment.entity.PaymentTransaction;
import com.team9.appointment.entity.enums.PaymentStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByRazorpayOrderId(String razorpayOrderId);

    boolean existsByAppointmentIdAndStatus(Long appointmentId, PaymentStatus status);

    @Query("""
        SELECT t FROM PaymentTransaction t
        JOIN FETCH t.appointment a
        JOIN FETCH a.timeSlot s
        JOIN FETCH t.customer c
        JOIN FETCH t.provider p
        JOIN FETCH p.user pu
        WHERE t.id = :id
        """)
    Optional<PaymentTransaction> findByIdWithDetails(@Param("id") Long id);

    @Query("""
        SELECT t FROM PaymentTransaction t
        JOIN FETCH t.appointment a
        JOIN FETCH a.timeSlot s
        JOIN FETCH t.customer c
        JOIN FETCH t.provider p
        JOIN FETCH p.user pu
        WHERE c.id = :customerId
        ORDER BY t.createdAt DESC
        """)
    List<PaymentTransaction> findByCustomerIdWithDetails(@Param("customerId") Long customerId);

    @Query("""
        SELECT t FROM PaymentTransaction t
        JOIN FETCH t.appointment a
        JOIN FETCH a.timeSlot s
        JOIN FETCH t.customer c
        JOIN FETCH t.provider p
        JOIN FETCH p.user pu
        ORDER BY t.createdAt DESC
        """)
    List<PaymentTransaction> findAllWithDetails();

    List<PaymentTransaction> findByStatus(PaymentStatus status);
}
