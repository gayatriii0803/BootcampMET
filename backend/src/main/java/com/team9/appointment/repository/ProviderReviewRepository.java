package com.team9.appointment.repository;

import com.team9.appointment.entity.ProviderReview;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProviderReviewRepository extends JpaRepository<ProviderReview, Long> {

    boolean existsByAppointmentId(Long appointmentId);

    @Query("""
        SELECT r FROM ProviderReview r
        JOIN FETCH r.customer c
        JOIN FETCH r.appointment a
        JOIN FETCH r.provider p
        JOIN FETCH p.user pu
        WHERE r.provider.id = :providerId
          AND (r.visible = true OR r.visible IS NULL)
        ORDER BY r.createdAt DESC
        """)
    List<ProviderReview> findByProviderIdWithCustomer(@Param("providerId") Long providerId);

    @Query("""
        SELECT r FROM ProviderReview r
        JOIN FETCH r.customer c
        JOIN FETCH r.appointment a
        JOIN FETCH r.provider p
        JOIN FETCH p.user pu
        ORDER BY r.createdAt DESC
        """)
    List<ProviderReview> findAllWithDetails();

    @Query("SELECT COALESCE(AVG(r.rating), 0) FROM ProviderReview r WHERE r.provider.id = :providerId AND (r.visible = true OR r.visible IS NULL)")
    Double findAverageRatingByProviderId(@Param("providerId") Long providerId);

    @Query("SELECT COUNT(r) FROM ProviderReview r WHERE r.provider.id = :providerId AND (r.visible = true OR r.visible IS NULL)")
    long countByProviderId(@Param("providerId") Long providerId);
}
