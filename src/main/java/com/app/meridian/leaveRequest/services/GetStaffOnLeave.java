package com.app.meridian.leaveRequest.services;

import java.time.LocalDate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.leaveRequest.LeaveRequestRepository;
import com.app.meridian.leaveRequest.enums.LeaveStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GetStaffOnLeave {

    private final LeaveRequestRepository leaveRequestRepository;

    /**
     * Dashboard count: staff whose approved leave covers today. One {@code count(distinct …)} in the
     * database instead of loading every approved leave and filtering it in memory.
     */
    @Transactional(readOnly = true)
    public long countToday() {
        return leaveRequestRepository.countDistinctStaffOnLeave(LeaveStatus.APPROVED, LocalDate.now());
    }
}
