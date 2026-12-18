package com.app.meridian.leaveRequest;

import java.time.LocalDate;
import java.util.List;
import com.app.meridian.leaveRequest.enums.LeaveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long>, JpaSpecificationExecutor<LeaveRequest> {

    List<LeaveRequest> findByStatus(LeaveStatus status);
    long countByStatus(LeaveStatus status);

    /** Distinct staff whose leave covers {@code day} — the dashboard's "on leave" number. */
    @Query("""
            select count(distinct leave.staff.id) from LeaveRequest leave
            where leave.status = :status and leave.fromDate <= :day and leave.toDate >= :day
            """)
    long countDistinctStaffOnLeave(@Param("status") LeaveStatus status, @Param("day") LocalDate day);

    /** Distinct staff whose leave overlaps {@code [from, to]} — the dashboard's date-range filter. */
    @Query("""
            select count(distinct leave.staff.id) from LeaveRequest leave
            where leave.status = :status and leave.fromDate <= :to and leave.toDate >= :from
            """)
    long countDistinctStaffOnLeaveBetween(@Param("status") LeaveStatus status,
            @Param("from") LocalDate from, @Param("to") LocalDate to);

}
