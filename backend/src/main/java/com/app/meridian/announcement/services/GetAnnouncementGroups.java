package com.app.meridian.announcement.services;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.announcement.dto.AnnouncementGroupDTO;
import com.app.meridian.announcement.dto.AnnouncementRecipientDTO;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.staff.enums.StaffRole;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.enums.StudentStatus;
import com.app.meridian.teachingAssignment.TeachingAssignment;
import com.app.meridian.teachingAssignment.TeachingAssignmentRepository;
import com.app.meridian.user.User;

import lombok.RequiredArgsConstructor;

/**
 * Class and teacher groups for the announcement recipient picker: each class's students, each class's
 * teachers (this session's teaching assignments plus the form teacher), each subject's teachers and each
 * department's teachers. Only active people are included.
 */
@Service
@RequiredArgsConstructor
public class GetAnnouncementGroups {

    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final ClassRoomRepository classRoomRepository;
    private final TeachingAssignmentRepository teachingAssignmentRepository;
    private final AcademicSessionRepository academicSessionRepository;

    @Transactional(readOnly = true)
    public List<AnnouncementGroupDTO> get() {
        Map<String, Map<Long, User>> classStudents = newBucket();
        Map<String, Map<Long, User>> classTeachers = newBucket();
        Map<String, Map<Long, User>> subjectTeachers = newBucket();
        Map<String, Map<Long, User>> departmentTeachers = newBucket();

        for (Student s : studentRepository.findAll()) {
            if (s.getStatus() == StudentStatus.ACTIVE && s.getCurrentClass() != null) {
                add(classStudents, s.getCurrentClass().getName(), s.getUser());
            }
        }

        for (ClassRoom c : classRoomRepository.findAll()) {
            if (c.getFormTeacher() != null) {
                add(classTeachers, c.getName(), c.getFormTeacher().getUser());
            }
        }

        List<TeachingAssignment> assignments = academicSessionRepository.findByIsCurrentTrue()
                .map(session -> teachingAssignmentRepository.findBySessionId(session.getId()))
                .orElseGet(List::of);
        for (TeachingAssignment a : assignments) {
            User teacher = a.getTeacher().getUser();
            add(classTeachers, a.getClassRoom().getName(), teacher);
            add(subjectTeachers, a.getSubject().getName(), teacher);
        }

        for (Staff staff : staffRepository.findAll()) {
            if (staff.getStaffRole() == StaffRole.TEACHER && staff.getDepartment() != null) {
                add(departmentTeachers, staff.getDepartment().getName(), staff.getUser());
            }
        }

        List<AnnouncementGroupDTO> out = new ArrayList<>();
        Set<String> classNames = new LinkedHashSet<>(classStudents.keySet());
        classNames.addAll(classTeachers.keySet());
        classNames.stream().sorted(String.CASE_INSENSITIVE_ORDER).forEach(name -> {
            push(out, "CLASS_STUDENTS", name + " students", name, classStudents);
            push(out, "CLASS_TEACHERS", name + " teachers", name, classTeachers);
        });
        subjectTeachers.keySet().forEach(name -> push(out, "SUBJECT_TEACHERS", name + " teachers", name, subjectTeachers));
        Set<String> taken = new LinkedHashSet<>();
        out.forEach(g -> taken.add(g.getLabel().toLowerCase()));
        departmentTeachers.keySet().forEach(name -> {
            if (!taken.contains((name + " teachers").toLowerCase())) {
                push(out, "DEPARTMENT_TEACHERS", name + " teachers", name, departmentTeachers);
            }
        });
        return out;
    }

    private static Map<String, Map<Long, User>> newBucket() {
        return new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    }

    private static void add(Map<String, Map<Long, User>> bucket, String name, User user) {
        if (name == null || user == null || !Boolean.TRUE.equals(user.getActive())) {
            return;
        }
        bucket.computeIfAbsent(name, k -> new LinkedHashMap<>()).putIfAbsent(user.getId(), user);
    }

    private static void push(List<AnnouncementGroupDTO> out, String kind, String label, String name,
            Map<String, Map<Long, User>> bucket) {
        Map<Long, User> members = bucket.get(name);
        if (members == null || members.isEmpty()) {
            return;
        }
        List<AnnouncementRecipientDTO> dtos = members.values().stream()
                .sorted(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(u -> new AnnouncementRecipientDTO(u.getId(), u.getFullName(), u.getRole()))
                .toList();
        out.add(new AnnouncementGroupDTO(kind + ":" + name, label, kind, dtos));
    }
}
