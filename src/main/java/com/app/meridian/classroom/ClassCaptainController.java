package com.app.meridian.classroom;

import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.student.services.GetCurrentStudent;
import com.app.meridian.term.services.GetActiveTerm;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/meridian/class-captains")
public class ClassCaptainController {

    private final ClassRoomRepository classRooms;
    private final EnrollmentRepository enrollments;
    private final GetActiveTerm getActiveTerm;
    private final GetCurrentStudent getCurrentStudent;

    public record Captains(Long captainId, Long assistantCaptainId) {}
    public record MyRole(String role, String className) {}

    @GetMapping("/{classId}")
    @PreAuthorize("hasRole('ADMIN')")
    public Captains get(@PathVariable Long classId) {
        ClassRoom room = find(classId);
        return new Captains(room.getCaptainId(), room.getAssistantCaptainId());
    }

    @PutMapping("/{classId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Captains set(@PathVariable Long classId, @RequestBody Captains request) {
        ClassRoom room = find(classId);
        if (request.captainId() != null && request.captainId().equals(request.assistantCaptainId())) {
            throw new BadRequestException("The captain and assistant must be different students");
        }
        Long session = getActiveTerm.get().getSession().getId();
        var roster = enrollments.findByClassRoomIdAndSessionId(classId, session).stream()
                .map(e -> e.getStudent().getId()).toList();
        for (Long id : new Long[] {request.captainId(), request.assistantCaptainId()}) {
            if (id != null && !roster.contains(id)) {
                throw new BadRequestException("Choose a student enrolled in this class this session");
            }
        }
        room.setCaptainId(request.captainId());
        room.setAssistantCaptainId(request.assistantCaptainId());
        classRooms.save(room);
        return request;
    }

    /** The signed-in student's post in their current class, if any. */
    @GetMapping("/me")
    @PreAuthorize("hasRole('STUDENT')")
    @Transactional(readOnly = true)
    public MyRole mine() {
        Long me = getCurrentStudent.get().getId();
        Long session = getActiveTerm.get().getSession().getId();
        return enrollments.findByStudentIdAndSessionId(me, session).map(e -> {
            ClassRoom room = e.getClassRoom();
            String role = Objects.equals(room.getCaptainId(), me) ? "Class Captain"
                    : Objects.equals(room.getAssistantCaptainId(), me) ? "Assistant Class Captain" : null;
            return new MyRole(role, room.getName());
        }).orElse(new MyRole(null, null));
    }

    private ClassRoom find(Long id) {
        return classRooms.findById(id).orElseThrow(() -> new NotFoundException("Class not found"));
    }
}
