package com.team9.appointment.repository;

import com.team9.appointment.entity.ProviderBreak;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderBreakRepository extends JpaRepository<ProviderBreak, Long> {

    List<ProviderBreak> findByProviderIdOrderByStartTimeAsc(Long providerId);
}
