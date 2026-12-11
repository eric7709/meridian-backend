package com.app.meridian.attendance.services;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.attendance.Attendance;
import com.app.meridian.attendance.AttendanceRepository;
import com.app.meridian.attendance.dto.AttendanceRegisterResponseDTO;
import com.app.meridian.attendance.dto.AttendanceRegisterRowDTO;
import com.app.meridian.config.SchoolCalendar;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.term.Term;
import com.app.meridian.term.services.GetActiveTerm;
import com.app.meridian.utils.EntityResolver;
import com.app.meridian.utils.ValidationUtils;

import lombok.RequiredArgsConstructor;

/**
 * The mark screen in one call: the active term, today's date and the roster — so the client sends
 * nothing but a class id. A requested {@code date} or {@code termId} still wins when given.
 */
@Service
@RequiredArgsConstructor
public class GetTodayRegister {

    private final EnrollmentRepository enrollmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final EntityResolver entityResolver;
    private final GetActiveTerm getActiveTerm;
    private final SchoolCalendar schoolCalendar;
    private final com.app.meridian.utils.AccessScope accessScope;

    @Transactional(readOnly = true)
    public AttendanceRegisterResponseDTO forClass(Long classId, Long termId, LocalDate date) {
        ValidationUtils.requireNonNull(classId, "Class");
        accessScope.requireClass(classId);
        Term term = termId == null ? getActiveTerm.get() : entityResolver.resolveTerm(termId);
        LocalDate day = date == null ? schoolCalendar.today() : date;

        List<Enrollment> roster = enrollmentRepository.findByClassRoomIdAndSessionId(classId,
                term.getSession().getId());
        if (roster.isEmpty()) {
            throw new BadRequestException("That class has no enrolled students for the session");
        }

        List<Long> studentIds = roster.stream().map(enrollment -> enrollment.getStudent().getId()).toList();
        Map<Long, Attendance> marks = new HashMap<>();
        for (Attendance record : attendanceRepository.findByDateAndStudentIdIn(day, studentIds)) {
            marks.put(record.getStudent().getId(), record);
        }

        List<AttendanceRegisterRowDTO> rows = roster.stream()
                .map(enrollment -> {
                    Long studentId = enrollment.getStudent().getId();
                    Attendance mark = marks.get(studentId);
                    return new AttendanceRegisterRowDTO(studentId, enrollment.getStudent().getStudentNo(),
                            enrollment.getStudent().getUser().getFullName(),
                            mark == null ? null : mark.getStatus());
                })
                .sorted(Comparator.comparing(AttendanceRegisterRowDTO::studentName,
                        String.CASE_INSENSITIVE_ORDER))
                .toList();

        return new AttendanceRegisterResponseDTO(term.getId(), term.getName().name(),
                term.getSession().getLabel(), day, marks.size(), rows);
    }
}
