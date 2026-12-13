package com.team9.appointment.repository;

import com.team9.appointment.entity.Provider;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProviderRepository extends JpaRepository<Provider, Long> {

    Optional<Provider> findByUserId(Long userId);

    @Query("SELECT p FROM Provider p JOIN FETCH p.user u WHERE p.id = :id")
    Optional<Provider> findByIdWithUser(@Param("id") Long id);

    @Query("SELECT p FROM Provider p JOIN FETCH p.user u WHERE u.id = :userId")
    Optional<Provider> findByUserIdWithUser(@Param("userId") Long userId);

    @Query("""
        SELECT p FROM Provider p
        JOIN FETCH p.user u
        WHERE u.isActive = true
          AND (:availableOnly = false OR p.isAvailable = true)
          AND (:department IS NULL OR :department = '' OR LOWER(p.departmentOrCategory) = LOWER(:department))
          AND (
            :query IS NULL OR :query = ''
            OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(p.specialization) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(p.departmentOrCategory) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(COALESCE(p.clinicOrLocation, '')) LIKE LOWER(CONCAT('%', :query, '%'))
          )
        ORDER BY p.isAvailable DESC, u.fullName ASC
        """)
    List<Provider> searchProviders(
            @Param("query") String query,
            @Param("department") String department,
            @Param("availableOnly") boolean availableOnly
    );

    @Query("""
        SELECT p FROM Provider p
        JOIN FETCH p.user u
        WHERE u.isActive = true
          AND (:availableOnly = false OR p.isAvailable = true)
          AND (:department IS NULL OR :department = '' OR LOWER(p.departmentOrCategory) = LOWER(:department))
          AND (:branchId IS NULL OR p.branch.id = :branchId)
          AND (
            :query IS NULL OR :query = ''
            OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(p.specialization) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(p.departmentOrCategory) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(COALESCE(p.clinicOrLocation, '')) LIKE LOWER(CONCAT('%', :query, '%'))
          )
        ORDER BY p.isAvailable DESC, u.fullName ASC
        """)
    List<Provider> searchProvidersByBranch(
            @Param("query") String query,
            @Param("department") String department,
            @Param("branchId") Long branchId,
            @Param("availableOnly") boolean availableOnly
    );

    long countByBranchId(Long branchId);

    @Query("SELECT DISTINCT p.departmentOrCategory FROM Provider p ORDER BY p.departmentOrCategory ASC")
    List<String> findDistinctDepartments();
}
