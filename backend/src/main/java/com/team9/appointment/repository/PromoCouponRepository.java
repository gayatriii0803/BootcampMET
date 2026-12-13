package com.team9.appointment.repository;

import com.team9.appointment.entity.PromoCoupon;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PromoCouponRepository extends JpaRepository<PromoCoupon, Long> {

    Optional<PromoCoupon> findByCodeIgnoreCase(String code);

    List<PromoCoupon> findAllByOrderByIdDesc();

    boolean existsByCodeIgnoreCase(String code);
}
