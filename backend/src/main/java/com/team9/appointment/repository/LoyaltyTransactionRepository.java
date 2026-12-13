package com.team9.appointment.repository;

import com.team9.appointment.entity.LoyaltyTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoyaltyTransactionRepository extends JpaRepository<LoyaltyTransaction, Long> {

    boolean existsByReferenceKey(String referenceKey);

    @Query("""
        SELECT t FROM LoyaltyTransaction t
        JOIN FETCH t.user u
        WHERE u.id = :userId
        ORDER BY t.createdAt DESC
        """)
    List<LoyaltyTransaction> findByUserIdOrderByCreatedAtDesc(@Param("userId") Long userId);

    @Query("""
        SELECT t FROM LoyaltyTransaction t
        JOIN FETCH t.user u
        ORDER BY t.createdAt DESC
        """)
    List<LoyaltyTransaction> findAllWithUserOrderByCreatedAtDesc();
}
