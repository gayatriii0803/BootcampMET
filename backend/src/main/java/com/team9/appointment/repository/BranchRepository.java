package com.team9.appointment.repository;

import com.team9.appointment.entity.Branch;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    boolean existsByCodeIgnoreCase(String code);

    @Query("""
        SELECT b FROM Branch b
        WHERE (:activeOnly = false OR b.isActive = true)
          AND (
            :query IS NULL OR :query = ''
            OR LOWER(b.name) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(b.city) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(b.code) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(b.address) LIKE LOWER(CONCAT('%', :query, '%'))
          )
        ORDER BY b.isActive DESC, b.name ASC
        """)
    List<Branch> searchBranches(
            @Param("query") String query,
            @Param("activeOnly") boolean activeOnly
    );
}
