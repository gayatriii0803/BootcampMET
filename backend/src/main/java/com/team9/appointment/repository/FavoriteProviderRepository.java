package com.team9.appointment.repository;

import com.team9.appointment.entity.FavoriteProvider;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FavoriteProviderRepository extends JpaRepository<FavoriteProvider, Long> {

    boolean existsByCustomerIdAndProviderId(Long customerId, Long providerId);

    Optional<FavoriteProvider> findByCustomerIdAndProviderId(Long customerId, Long providerId);

    @Query("SELECT f.provider.id FROM FavoriteProvider f WHERE f.customer.id = :customerId")
    List<Long> findProviderIdsByCustomerId(@Param("customerId") Long customerId);
}
