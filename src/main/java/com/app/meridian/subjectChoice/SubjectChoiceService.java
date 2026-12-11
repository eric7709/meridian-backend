package com.app.meridian.subjectChoice;

import java.util.*;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.exceptions.BadRequestException;
import com.app.meridian.exceptions.NotFoundException;
import com.app.meridian.student.Student;
import com.app.meridian.student.services.GetCurrentStudent;
import com.app.meridian.subject.Subject;
import com.app.meridian.subject.SubjectRepository;
import com.app.meridian.subjectChoice.dto.*;
import lombok.RequiredArgsConstructor;

@Service @RequiredArgsConstructor
public class SubjectChoiceService {
    private final ClassRoomRepository classRooms;
    private final SubjectRepository subjects;
    private final SubjectChoiceGroupRepository groups;
    private final ClassSubjectOfferingRepository offerings;
    private final StudentSubjectRegistrationRepository registrations;
    private final EnrollmentRepository enrollments;
    private final GetCurrentStudent currentStudent;
    private final AcademicSessionRepository academicSessions;

    @Transactional(readOnly = true)
    public SubjectChoiceConfigResponse getConfig(Long classId) {
        ClassRoom room = classRooms.findById(classId).orElseThrow(() -> new NotFoundException("Class not found"));
        List<ClassSubjectOffering> rows = offerings.findByClassRoomId(classId);
        List<SubjectChoiceConfigResponse.SubjectItem> compulsory = rows.stream().filter(ClassSubjectOffering::isCompulsory).map(x -> item(x.getSubject())).toList();
        List<SubjectChoiceConfigResponse.ChoiceGroup> choiceGroups = groups.findByClassRoomIdOrderById(classId).stream().map(g ->
            new SubjectChoiceConfigResponse.ChoiceGroup(g.getId(), g.getName(), g.getRequiredSelections(), rows.stream().filter(x -> x.getChoiceGroup()!=null && x.getChoiceGroup().getId().equals(g.getId())).map(x -> item(x.getSubject())).toList())
        ).toList();
        return new SubjectChoiceConfigResponse(room.getId(), compulsory, choiceGroups);
    }

    /** A new class starts from another class's subject list: same compulsory subjects, same optional groups. */
    @Transactional
    public void copyConfig(Long sourceClassId, ClassRoom target) {
        if (sourceClassId == null || sourceClassId.equals(target.getId())) {
            return;
        }
        classRooms.findById(sourceClassId).orElseThrow(() -> new NotFoundException("The class to copy subjects from was not found"));
        List<ClassSubjectOffering> rows = offerings.findByClassRoomId(sourceClassId);
        for (ClassSubjectOffering row : rows) {
            if (row.isCompulsory()) {
                addOffering(target, row.getSubject(), null, true);
            }
        }
        for (SubjectChoiceGroup source : groups.findByClassRoomIdOrderById(sourceClassId)) {
            SubjectChoiceGroup copy = new SubjectChoiceGroup();
            copy.setClassRoom(target);
            copy.setName(source.getName());
            copy.setRequiredSelections(source.getRequiredSelections());
            copy = groups.save(copy);
            for (ClassSubjectOffering row : rows) {
                if (row.getChoiceGroup() != null && row.getChoiceGroup().getId().equals(source.getId())) {
                    addOffering(target, row.getSubject(), copy, false);
                }
            }
        }
    }

    @Transactional
    public SubjectChoiceConfigResponse saveConfig(Long classId, SubjectChoiceConfigRequest request) {
        ClassRoom room = classRooms.findById(classId).orElseThrow(() -> new NotFoundException("Class not found"));
        Set<Long> seen = new HashSet<>();
        List<Long> compulsoryIds = request.compulsorySubjectIds()==null ? List.of() : request.compulsorySubjectIds();
        for (Long id : compulsoryIds) if (id==null || !seen.add(id)) throw new BadRequestException("A subject can only appear once in a class configuration");
        List<SubjectChoiceConfigRequest.ChoiceGroupRequest> requestedGroups = request.groups()==null ? List.of() : request.groups();
        for (var group : requestedGroups) {
            if (group.name()==null || group.name().isBlank() || group.requiredSelections()<1 || group.subjectIds()==null || group.subjectIds().size()<group.requiredSelections()) throw new BadRequestException("Each optional group needs a name and enough subjects for its selection limit");
            for (Long id : group.subjectIds()) if (id==null || !seen.add(id)) throw new BadRequestException("A subject can only appear once in a class configuration");
        }
        // Preserve historical student registrations; only the class configuration is replaced.
        offerings.deleteAllInBatch(offerings.findByClassRoomId(classId));
        groups.deleteAllInBatch(groups.findByClassRoomIdOrderById(classId));
        for (Long id : compulsoryIds) addOffering(room, resolveSubject(id), null, true);
        for (var spec : requestedGroups) {
            SubjectChoiceGroup group = new SubjectChoiceGroup(); group.setClassRoom(room); group.setName(spec.name().trim()); group.setRequiredSelections(spec.requiredSelections()); group = groups.save(group);
            for (Long id : spec.subjectIds()) addOffering(room, resolveSubject(id), group, false);
        }
        return getConfig(classId);
    }

    @Transactional
    public void addCompulsoryForEnrollment(Enrollment enrollment) {
        for (ClassSubjectOffering offering : offerings.findByClassRoomId(enrollment.getClassRoom().getId())) {
            if (offering.isCompulsory()) {
                StudentSubjectRegistration row = new StudentSubjectRegistration(); row.setEnrollment(enrollment); row.setSubject(offering.getSubject()); row.setCompulsory(true); registrations.save(row);
            }
        }
    }

    @Transactional(readOnly = true)
    public StudentSubjectChoiceResponse getMyChoices() {
        Enrollment enrollment = currentEnrollment();
        SubjectChoiceConfigResponse config = getConfig(enrollment.getClassRoom().getId());
        List<StudentSubjectRegistration> saved = registrations.findByEnrollmentId(enrollment.getId());
        Set<Long> savedIds = saved.stream().map(x -> x.getSubject().getId()).collect(Collectors.toSet());
        boolean submitted = enrollment.isSubjectChoicesSubmitted();
        return new StudentSubjectChoiceResponse(enrollment.getId(), enrollment.getClassRoom().getName(), enrollment.getSession().getLabel(), submitted, config.compulsorySubjects(), config.groups(), savedIds.stream().toList());
    }

    @Transactional
    public StudentSubjectChoiceResponse submitMyChoices(SubmitStudentSubjectChoicesRequest request) {
        Enrollment enrollment = currentEnrollment();
        List<StudentSubjectRegistration> existing = registrations.findByEnrollmentId(enrollment.getId());
        if (enrollment.isSubjectChoicesSubmitted()) throw new BadRequestException("Your optional subject choices have already been submitted and cannot be changed");
        SubjectChoiceConfigResponse config = getConfig(enrollment.getClassRoom().getId());
        Set<Long> selected = request.subjectIds()==null ? Set.of() : new HashSet<>(request.subjectIds());
        if (request.subjectIds()==null || selected.size()!=request.subjectIds().size()) throw new BadRequestException("Please select each optional subject only once");
        Set<Long> compulsoryIds = config.compulsorySubjects().stream().map(SubjectChoiceConfigResponse.SubjectItem::id).collect(Collectors.toSet());
        if (selected.stream().anyMatch(compulsoryIds::contains)) throw new BadRequestException("Compulsory subjects are assigned automatically");
        Set<Long> allowed = config.groups().stream().flatMap(g -> g.subjects().stream()).map(SubjectChoiceConfigResponse.SubjectItem::id).collect(Collectors.toSet());
        if (!allowed.containsAll(selected)) throw new BadRequestException("One or more selected subjects are not available for your class");
        for (var group : config.groups()) {
            long count = group.subjects().stream().filter(s -> selected.contains(s.id())).count();
            if (count != group.requiredSelections()) throw new BadRequestException("Choose exactly " + group.requiredSelections() + " subject(s) from " + group.name());
        }
        for (Long id : selected) { StudentSubjectRegistration row = new StudentSubjectRegistration(); row.setEnrollment(enrollment); row.setSubject(resolveSubject(id)); row.setCompulsory(false); registrations.save(row); }
        enrollment.setSubjectChoicesSubmitted(true);
        enrollments.save(enrollment);
        return getMyChoices();
    }

    private Enrollment currentEnrollment() {
        Student student = currentStudent.get();
        var session = academicSessions.findByIsCurrentTrue()
                .orElseThrow(() -> new BadRequestException("There is no active academic session"));
        return enrollments.findByStudentIdAndSessionId(student.getId(), session.getId())
                .orElseThrow(() -> new BadRequestException("You do not have an enrollment in the active academic session yet"));
    }
    private Subject resolveSubject(Long id) { return subjects.findById(id).orElseThrow(() -> new NotFoundException("Subject not found: " + id)); }
    private void addOffering(ClassRoom room, Subject subject, SubjectChoiceGroup group, boolean compulsory) { ClassSubjectOffering row = new ClassSubjectOffering(); row.setClassRoom(room); row.setSubject(subject); row.setChoiceGroup(group); row.setCompulsory(compulsory); offerings.save(row); }
    private SubjectChoiceConfigResponse.SubjectItem item(Subject subject) { return new SubjectChoiceConfigResponse.SubjectItem(subject.getId(), subject.getName(), subject.getCode()); }
}
