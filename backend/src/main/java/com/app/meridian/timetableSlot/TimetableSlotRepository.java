package com.app.meridian.timetableSlot;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, Long>, JpaSpecificationExecutor<TimetableSlot> {

    List<TimetableSlot> findByTermIdOrderByStartTimeAsc(Long termId);
    List<TimetableSlot> findByTermIdAndAssignmentClassRoomId(Long termId, Long classId);

    /** Every slot that uses this assignment, as its main assignment or as a co-teacher. */
    @Query("select distinct s from TimetableSlot s left join s.additionalAssignments a "
            + "where s.assignment.id = :assignmentId or a.id = :assignmentId")
    List<TimetableSlot> findAllUsingAssignment(@Param("assignmentId") Long assignmentId);

}
