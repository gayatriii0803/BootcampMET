package com.team9.appointment.repository;

import com.team9.appointment.entity.ProviderHoliday;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderHolidayRepository extends JpaRepository<ProviderHoliday, Long> {

    List<ProviderHoliday> findByProviderIdOrderByHolidayDateAsc(Long providerId);

    List<ProviderHoliday> findByProviderIdAndHolidayDateBetweenOrderByHolidayDateAsc(
            Long providerId,
            LocalDate fromDate,
            LocalDate toDate
    );

    Optional<ProviderHoliday> findByProviderIdAndHolidayDate(Long providerId, LocalDate holidayDate);

    boolean existsByProviderIdAndHolidayDate(Long providerId, LocalDate holidayDate);
}
