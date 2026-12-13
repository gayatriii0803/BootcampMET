package com.team9.appointment.repository;

import com.team9.appointment.entity.User;
import com.team9.appointment.entity.enums.Role;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    Optional<User> findByReferralCodeIgnoreCase(String referralCode);
    List<User> findByRole(Role role);
    long countByRole(Role role);
    List<User> findAllByOrderByCreatedAtDesc();
}
