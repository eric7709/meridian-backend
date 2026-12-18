package com.app.meridian.subject;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.department.Department;
import com.app.meridian.department.DepartmentRepository;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.subject.enums.SubjectLevel;
import com.app.meridian.subjectChoice.ClassSubjectOffering;
import com.app.meridian.subjectChoice.ClassSubjectOfferingRepository;
import com.app.meridian.subjectChoice.StudentSubjectRegistration;
import com.app.meridian.subjectChoice.StudentSubjectRegistrationRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Adds twelve junior secondary subjects and puts them on every JSS class. Safe on a database that
 * already has data: nothing is wiped, and once the subjects exist a restart changes nothing, so
 * whatever an admin later removes from a class stays removed.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "meridian.seed.enabled", havingValue = "true")
public class JssSubjectSeeder {

    private static final String[][] SUBJECTS = {
            {"Basic Science", "BSC101"},
            {"Basic Technology", "BTE101"},
            {"Social Studies", "SOS101"},
            {"Civic Education", "CVE101"},
            {"Business Studies", "BUS101"},
            {"Agricultural Science", "AGR101"},
            {"Home Economics", "HEC101"},
            {"Physical and Health Education", "PHE101"},
            {"Cultural and Creative Arts", "CCA101"},
            {"History", "HIS101"},
            {"French", "FRE101"},
            {"Yoruba Language", "YOR101"},
    };

    /** The subjects DataSeeder creates; JSS students take these too. */
    private static final List<String> CORE_CODES = List.of("MTH101", "ENG101", "CSC101");

    private final SubjectRepository subjectRepository;
    private final DepartmentRepository departmentRepository;
    private final ClassRoomRepository classRoomRepository;
    private final ClassSubjectOfferingRepository offeringRepository;
    private final AcademicSessionRepository sessionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final StudentSubjectRegistrationRepository registrationRepository;

    /** Runs after the start-up seeders, so the school they create is already there. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seed() {
        Department junior = departmentRepository.findByNameIgnoreCase("Junior").orElse(null);
        List<Subject> existing = subjectRepository.findAll();
        List<Subject> added = new ArrayList<>();
        for (String[] row : SUBJECTS) {
            boolean present = existing.stream().anyMatch(
                    s -> s.getName().equalsIgnoreCase(row[0]) || row[1].equalsIgnoreCase(s.getCode()));
            if (present) {
                continue;
            }
            Subject subject = new Subject();
            subject.setName(row[0]);
            subject.setCode(row[1]);
            subject.setLevel(SubjectLevel.JSS);
            subject.setDepartment(junior);
            added.add(subjectRepository.save(subject));
        }
        if (added.isEmpty()) {
            return;
        }

        List<Subject> offered = new ArrayList<>(added);
        CORE_CODES.forEach(code -> subjectRepository.findByCodeIgnoreCase(code).ifPresent(offered::add));
        classRoomRepository.findAll().stream()
                .filter(room -> room.getLevel() != null && room.getLevel().name().startsWith("JSS"))
                .forEach(room -> offer(room, offered));
        log.info("Seeded {} JSS subjects", added.size());
    }

    /** Adds what the class is missing as compulsory, including for students already enrolled this session. */
    private void offer(ClassRoom room, List<Subject> subjects) {
        List<Long> onClass = offeringRepository.findByClassRoomId(room.getId()).stream()
                .map(offering -> offering.getSubject().getId())
                .toList();
        List<Enrollment> enrolled = sessionRepository.findByIsCurrentTrue()
                .map(session -> enrollmentRepository.findByClassRoomIdAndSessionId(room.getId(), session.getId()))
                .orElse(List.of());
        for (Subject subject : subjects) {
            if (onClass.contains(subject.getId())) {
                continue;
            }
            ClassSubjectOffering offering = new ClassSubjectOffering();
            offering.setClassRoom(room);
            offering.setSubject(subject);
            offering.setCompulsory(true);
            offeringRepository.save(offering);
            enrolled.forEach(enrollment -> register(enrollment, subject));
        }
    }

    private void register(Enrollment enrollment, Subject subject) {
        boolean registered = registrationRepository.findByEnrollmentId(enrollment.getId()).stream()
                .anyMatch(r -> r.getSubject().getId().equals(subject.getId()));
        if (registered) {
            return;
        }
        StudentSubjectRegistration row = new StudentSubjectRegistration();
        row.setEnrollment(enrollment);
        row.setSubject(subject);
        row.setCompulsory(true);
        registrationRepository.save(row);
    }
}