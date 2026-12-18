package com.app.meridian.branch;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BranchRepository extends JpaRepository<Branch, Long> {
    Optional<Branch> findByNameIgnoreCase(String name);

    /** Serializes staff-number allocation within one branch. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Branch b where b.id = :id")
    Optional<Branch> findByIdForUpdate(@Param("id") Long id);

    interface BranchOption {
        Long getId();
        String getName();
    }

    // Native query intentionally bypasses the Hibernate branch filter. The
    // superadmin needs the complete list even while a specific branch is active.
    @Query(value = "select id as id, name as name from branches order by name", nativeQuery = true)
    List<BranchOption> findAllBranchOptions();

    // Used only by the superadmin branch-management screen. Native SQL bypasses
    // the active-branch Hibernate filter while leaving ordinary branch reads unchanged.
    @Query(value = "select * from branches order by name", nativeQuery = true)
    List<Branch> findAllForSuperadminManagement();
}
