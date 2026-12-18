package com.app.meridian.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {

    // Superadmin-only administrator listing. Native SQL intentionally bypasses
    // the selected-branch Hibernate filter; general user searches remain filtered.
    @Query(value = "select * from users where role in ('ADMIN', 'SUPERADMIN') order by created_at desc", nativeQuery = true)
    java.util.List<User> findAdministratorsAcrossAllBranches();

    @Query(value = "select * from users where id = :id and role in ('ADMIN', 'SUPERADMIN')", nativeQuery = true)
    Optional<User> findAdministratorByIdAcrossAllBranches(@Param("id") Long id);

    boolean existsByIdentifierIgnoreCase(String value);
    boolean existsByIdentifierIgnoreCaseAndIdNot(String value, Long id);
    Optional<User> findByIdentifierIgnoreCase(String value);
    boolean existsByEmailIgnoreCase(String value);
    boolean existsByEmailIgnoreCaseAndIdNot(String value, Long id);
    Optional<User> findByEmailIgnoreCase(String value);

    // A login ID and an email are unique across ALL branches (one login screen, one users table), but the
    // branch filter hides other branches' rows from the derived queries above. A duplicate in another branch
    // therefore slips past them and only fails at the database. Native SQL is not filtered, so use these
    // for "is it already taken?" checks.

    @Query(value = "select count(*) from users where lower(identifier) = lower(:value)", nativeQuery = true)
    long countByIdentifierInAnyBranch(@Param("value") String value);

    @Query(value = "select count(*) from users where lower(identifier) = lower(:value) and id <> :id", nativeQuery = true)
    long countByIdentifierInAnyBranchExcluding(@Param("value") String value, @Param("id") Long id);

    @Query(value = "select count(*) from users where lower(email) = lower(:value)", nativeQuery = true)
    long countByEmailInAnyBranch(@Param("value") String value);

    @Query(value = "select count(*) from users where lower(email) = lower(:value) and id <> :id", nativeQuery = true)
    long countByEmailInAnyBranchExcluding(@Param("value") String value, @Param("id") Long id);

    default boolean identifierTaken(String value) {
        return countByIdentifierInAnyBranch(value) > 0;
    }

    default boolean identifierTakenByAnother(String value, Long id) {
        return countByIdentifierInAnyBranchExcluding(value, id) > 0;
    }

    default boolean emailTaken(String value) {
        return countByEmailInAnyBranch(value) > 0;
    }

    default boolean emailTakenByAnother(String value, Long id) {
        return countByEmailInAnyBranchExcluding(value, id) > 0;
    }

    /** The only way an account changes branch; used by transfers. */
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true)
    @Query(value = "update users set branch_id = :branchId, updated_at = current_timestamp where id = :id", nativeQuery = true)
    void moveToBranch(@Param("id") Long id, @Param("branchId") Long branchId);
}
