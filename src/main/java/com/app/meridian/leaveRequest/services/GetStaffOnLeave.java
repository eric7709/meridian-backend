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

    /**
     * Staff whose approved leave overlaps the range. Either end may be null (open-ended); both null
     * means "today", which is what the dashboard showed before it had a date filter.
     */
    @Transactional(readOnly = true)
    public long countBetween(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return countToday();
        }
        LocalDate lo = from != null ? from : LocalDate.of(1900, 1, 1);
        LocalDate hi = to != null ? to : LocalDate.of(2999, 12, 31);
        return leaveRequestRepository.countDistinctStaffOnLeaveBetween(LeaveStatus.APPROVED, lo, hi);
    }
}
