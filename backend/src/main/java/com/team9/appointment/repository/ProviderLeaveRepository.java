package com.team9.appointment.repository;

import com.team9.appointment.entity.ProviderLeave;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProviderLeaveRepository extends JpaRepository<ProviderLeave, Long> {

    List<ProviderLeave> findByProviderIdAndActiveTrueOrderByStartDateAsc(Long providerId);

    @Query("""
        SELECT l FROM ProviderLeave l
        WHERE l.provider.id = :providerId
          AND l.active = true
          AND l.startDate <= :toDate
          AND l.endDate >= :fromDate
        ORDER BY l.startDate ASC
        """)
    List<ProviderLeave> findOverlappingLeaves(
            @Param("providerId") Long providerId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );
}
