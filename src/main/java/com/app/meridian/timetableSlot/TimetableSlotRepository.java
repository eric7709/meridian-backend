package com.app.meridian.timetableSlot;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TimetableSlotRepository extends JpaRepository<TimetableSlot, Long>, JpaSpecificationExecutor<TimetableSlot> {

    List<TimetableSlot> findByTermIdOrderByStartTimeAsc(Long termId);
    List<TimetableSlot> findByTermIdAndAssignmentClassRoomId(Long termId, Long classId);

}
