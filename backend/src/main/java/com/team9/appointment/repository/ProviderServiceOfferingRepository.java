package com.team9.appointment.repository;

import com.team9.appointment.entity.ProviderServiceOffering;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderServiceOfferingRepository extends JpaRepository<ProviderServiceOffering, Long> {

    List<ProviderServiceOffering> findByProviderIdAndIsActiveTrueOrderByPriceAsc(Long providerId);

    List<ProviderServiceOffering> findByProviderIdOrderByIdDesc(Long providerId);
}
