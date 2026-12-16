package com.app.meridian.transfer;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.app.meridian.common.PageResponse;
import com.app.meridian.transfer.dto.StaffTransferRequestDTO;
import com.app.meridian.transfer.dto.TransferHistoryDTO;
import com.app.meridian.transfer.dto.StudentTransferRequestDTO;
import com.app.meridian.transfer.dto.TransferResultDTO;
import com.app.meridian.transfer.services.GetTransferHistory;
import com.app.meridian.transfer.services.TransferStaff;
import com.app.meridian.transfer.services.TransferStudents;

import lombok.RequiredArgsConstructor;

/**
 * Moves people between branches. Superadmin only, and the request must be made with no branch
 * selected (empty X-Branch-Id), otherwise the branch filter hides the rows on the other side.
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/transfers")
@PreAuthorize("hasRole('SUPERADMIN')")
public class TransferController {

    private final TransferStudents transferStudents;
    private final TransferStaff transferStaff;
    private final GetTransferHistory getTransferHistory;

    @GetMapping("/history")
    public PageResponse<TransferHistoryDTO> history(@RequestParam(required = false) String search,
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int limit) {
        return PageResponse.of(getTransferHistory.search(search, page, limit));
    }

    @PostMapping("/students")
    public TransferResultDTO students(@RequestBody StudentTransferRequestDTO request) {
        return transferStudents.transfer(request);
    }

    @PostMapping("/staff")
    public TransferResultDTO staff(@RequestBody StaffTransferRequestDTO request) {
        return transferStaff.transfer(request);
    }
}
