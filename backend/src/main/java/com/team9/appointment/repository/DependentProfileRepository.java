package com.team9.appointment.repository;

import com.team9.appointment.entity.DependentProfile;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DependentProfileRepository extends JpaRepository<DependentProfile, Long> {

    List<DependentProfile> findByUserIdOrderByCreatedAtAsc(Long userId);

    Optional<DependentProfile> findByIdAndUserId(Long id, Long userId);
}
