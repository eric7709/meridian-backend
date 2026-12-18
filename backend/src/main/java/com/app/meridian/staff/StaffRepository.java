package com.app.meridian.staff;

import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import com.app.meridian.staff.enums.StaffRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface StaffRepository extends JpaRepository<Staff, Long>, JpaSpecificationExecutor<Staff> {

    interface PrincipalOption {
        Long getId();
        String getFullName();
        String getEmail();
    }

    @Query(value = "select s.id as id, u.full_name as fullName, u.email as email " +
            "from staff s join users u on u.id = s.user_id " +
            "where u.role = 'PRINCIPAL' and (:search = '' or " +
            "lower(u.full_name) like lower(concat('%', :search, '%')) or " +
            "lower(u.email) like lower(concat('%', :search, '%'))) " +
            "order by u.full_name", nativeQuery = true)
    List<PrincipalOption> findPrincipalStaff(@Param("search") String search);



    /** Global lookup: native SQL bypasses the active Hibernate branch filter. */
    @org.springframework.data.jpa.repository.Query(value = "select staff_no from staff where upper(staff_no) like upper(concat(:prefix, '%'))", nativeQuery = true)
    List<String> findStaffNumbersByPrefixGlobally(@org.springframework.data.repository.query.Param("prefix") String prefix);

    boolean existsByStaffNoIgnoreCase(String value);
    boolean existsByStaffNoIgnoreCaseAndIdNot(String value, Long id);
    Optional<Staff> findByStaffNoIgnoreCase(String value);
    Optional<Staff> findByUserId(Long userId);
    List<Staff> findByStaffRole(StaffRole staffRole);

}
