package com.app.meridian.config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.announcement.Announcement;
import com.app.meridian.announcement.AnnouncementRepository;
import com.app.meridian.announcement.enums.AnnouncementAudience;
import com.app.meridian.cache.CacheNames;
import com.app.meridian.attendance.Attendance;
import com.app.meridian.attendance.AttendanceRepository;
import com.app.meridian.attendance.enums.AttendanceStatus;
import com.app.meridian.auditLog.AuditLog;
import com.app.meridian.auditLog.AuditLogRepository;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.classroom.enums.Level;
import com.app.meridian.department.Department;
import com.app.meridian.department.DepartmentRepository;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.feePayment.FeePayment;
import com.app.meridian.feePayment.FeePaymentRepository;
import com.app.meridian.gradeScale.GradeScale;
import com.app.meridian.gradeScale.GradeScaleRepository;
import com.app.meridian.leaveRequest.LeaveRequest;
import com.app.meridian.leaveRequest.LeaveRequestRepository;
import com.app.meridian.leaveRequest.enums.LeaveStatus;
import com.app.meridian.prefect.PrefectAssignment;
import com.app.meridian.prefect.PrefectAssignmentRepository;
import com.app.meridian.prefect.PrefectPost;
import com.app.meridian.prefect.PrefectPostRepository;
import com.app.meridian.resultSheet.ResultSheet;
import com.app.meridian.resultSheet.ResultSheetRepository;
import com.app.meridian.resultSheet.enums.ResultSheetStatus;
import com.app.meridian.schoolSettings.SchoolSettings;
import com.app.meridian.schoolSettings.SchoolSettingsRepository;
import com.app.meridian.score.Score;
import com.app.meridian.score.ScoreRepository;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;
import com.app.meridian.student.Student;
import com.app.meridian.student.StudentRepository;
import com.app.meridian.student.enums.Gender;
import com.app.meridian.student.enums.StudentStatus;
import com.app.meridian.subject.Subject;
import com.app.meridian.subject.SubjectRepository;
import com.app.meridian.subject.enums.SubjectLevel;
import com.app.meridian.teachingAssignment.TeachingAssignment;
import com.app.meridian.teachingAssignment.TeachingAssignmentRepository;
import com.app.meridian.term.Term;
import com.app.meridian.termReport.services.ComputeTermReports;
import com.app.meridian.term.TermRepository;
import com.app.meridian.term.enums.TermName;
import com.app.meridian.timetableSlot.TimetableSlot;
import com.app.meridian.timetableSlot.TimetableSlotRepository;
import com.app.meridian.timetableSlot.enums.DayOfWeek;
import com.app.meridian.user.User;
import com.app.meridian.user.UserRepository;
import com.app.meridian.user.enums.Role;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Seeds a whole school on first boot (dev/profile only): grading scale, two sessions, 36 classes,
 * 1,248 students, 86 staff, fees, result sheets with scores, attendance, leave requests,
 * announcements and the admin activity timeline.
 *
 * <p>
 * The point is a frontend with something to page through on the very first run: every list endpoint
 * has enough rows to exercise search, sorting and pagination, and the dashboard cards show numbers
 * that look like a real school.
 *
 * <p>
 * Every account uses the password "Password@123" — see SEEDED-CREDENTIALS.md. The hash is computed
 * <b>once</b> and reused: bcrypt at strength 10 costs ~80 ms, so 1,300 accounts would otherwise add
 * almost two minutes to startup.
 *
 * <p>
 * Two ordering rules are load-bearing for {@code scripts/smoke-test.sh}, which drives the same
 * database: the three documented students must be the first rows created (the script scores student
 * ids 1 and 2), and the last teaching assignment created must be the teacher's SS2 A one, so
 * {@code GET /assignments} hands the script an assignment that account owns. Result sheets are
 * seeded only for SS3 A and SS1 B, never SS2 A, so the script's "one approved subject" check still
 * holds.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "meridian.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final String PASSWORD = "Password@123";

    // ------------------------------------------------------------------ volumes
    // Turn these two numbers and the whole school scales with them.
    private static final int STUDENT_COUNT = 1248;
    private static final int TEACHER_COUNT = 84;
    private static final int ARMS_PER_LEVEL = 6;
    /** How much of the school has paid: 85% of the students, one payment each. */
    private static final int PAID_PERCENT = 85;
    private static final List<String> PREFECT_TITLES = List.of(
            "Head Boy", "Head Girl", "Deputy Head Boy", "Deputy Head Girl",
            "Social Prefect", "Sports Prefect", "Academic Prefect", "Health Prefect",
            "Library Prefect", "Timekeeper", "Sanitation Prefect", "Press Prefect",
            "Protocol Prefect");

    private static final String[] FIRST_NAMES = {
            "Amaka", "Tunde", "Grace", "Chidi", "Ngozi", "Emeka", "Fatima", "Ibrahim", "Blessing",
            "Oluwaseun", "Adaeze", "Kelechi", "Ifeoma", "Yusuf", "Halima", "Segun", "Bisi", "Uche",
            "Nnamdi", "Zainab", "Musa", "Chiamaka", "Damilola", "Tobi", "Funke", "Obinna", "Aisha",
            "Ezinne", "Femi", "Nkechi", "Samuel", "Rukayat", "Kunle", "Chinaza", "Bola", "Ada",
            "Peter", "Amina", "Joshua", "Temitope", "Maryam", "Daniel", "Chisom", "Hauwa", "Victor",
            "Uzo", "Loveth", "Bashir", "Onyeka", "Precious",
    };

    private static final String[] LAST_NAMES = {
            "Obi", "Bello", "Eze", "Adeyemi", "Nwosu", "Salami", "Okonkwo", "Balogun", "Okafor",
            "Abubakar", "Adeleke", "Chukwu", "Danjuma", "Ezeani", "Falade", "Garba", "Hassan",
            "Ige", "Jibril", "Kalu", "Lawal", "Mba", "Nnamani", "Ogundipe", "Peters", "Quadri",
            "Rotimi", "Suleiman", "Tijani", "Umeh", "Vincent", "Wasiu", "Yakubu", "Zubair",
    };

    /** Subjects seeded per class; kept to the core a school actually offers. */
    private record SubjectSeed(String name, String code, SubjectLevel level, String department) {
    }

    private static final List<SubjectSeed> SUBJECTS = List.of(
            new SubjectSeed("Mathematics", "MTH101", SubjectLevel.ALL, "Sciences"),
            new SubjectSeed("English Language", "ENG101", SubjectLevel.ALL, "Languages"),
            new SubjectSeed("Basic Science", "BSC101", SubjectLevel.JSS, "Sciences"),
            new SubjectSeed("Social Studies", "SOS101", SubjectLevel.JSS, "Commercial"),
            new SubjectSeed("Civic Education", "CIV101", SubjectLevel.ALL, "Commercial"),
            new SubjectSeed("Computer Science", "CSC101", SubjectLevel.ALL, "Sciences"),
            new SubjectSeed("Physics", "PHY101", SubjectLevel.SS, "Sciences"),
            new SubjectSeed("Chemistry", "CHM101", SubjectLevel.SS, "Sciences"),
            new SubjectSeed("Biology", "BIO101", SubjectLevel.SS, "Sciences"),
            new SubjectSeed("Economics", "ECO101", SubjectLevel.SS, "Commercial"),
            new SubjectSeed("Government", "GOV101", SubjectLevel.SS, "Commercial"),
            new SubjectSeed("Literature in English", "LIT101", SubjectLevel.ALL, "Languages"));

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final StaffRepository staffRepository;
    private final DepartmentRepository departmentRepository;
    private final AcademicSessionRepository sessionRepository;
    private final TermRepository termRepository;
    private final ClassRoomRepository classRoomRepository;
    private final SubjectRepository subjectRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final TeachingAssignmentRepository assignmentRepository;
    private final TimetableSlotRepository timetableSlotRepository;
    private final GradeScaleRepository gradeScaleRepository;
    private final AnnouncementRepository announcementRepository;
    private final SchoolSettingsRepository schoolSettingsRepository;
    private final AuditLogRepository auditLogRepository;
    private final FeePaymentRepository feePaymentRepository;
    private final com.app.meridian.feePayment.FeeStructureRepository feeStructureRepository;
    private final ResultSheetRepository resultSheetRepository;
    private final ScoreRepository scoreRepository;
    private final AttendanceRepository attendanceRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final PrefectPostRepository prefectPostRepository;
    private final PrefectAssignmentRepository prefectAssignmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final ComputeTermReports computeTermReports;
    private final CacheManager cacheManager;

    @PersistenceContext
    private EntityManager entityManager;

    private final Random random = new Random(20260914L);
    private final List<GradeScale> gradeScale = new ArrayList<>();

    /** One bcrypt hash for every seeded account — see the class comment. */
    private String passwordHash;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            seedPrefects(studentRepository.findAll());
            log.info("Seed skipped: data already present");
            return;
        }
        long started = System.currentTimeMillis();
        passwordHash = passwordEncoder.encode(PASSWORD);

        seedGradeScale();
        List<Department> departments = departments();
        java.util.Map<String, Department> staffUnits = staffOnlyDepartments();
        // six sessions so the "Enrollment Trends" chart has six years to draw
        List<AcademicSession> sessions = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            boolean isCurrent = i == 5;
            sessions.add(session((2021 + i) + "/" + (2022 + i),
                    LocalDate.of(2021 + i, 9, 14), LocalDate.of(2022 + i, 7, 16), isCurrent));
        }
        AcademicSession current = sessions.get(sessions.size() - 1);
        Term first = null;
        for (AcademicSession session : sessions) {
            boolean isCurrent = session.getId().equals(current.getId());
            Term term = term(session, TermName.FIRST, isCurrent, isCurrent);
            if (isCurrent) {
                first = term;
            }
        }
        term(current, TermName.SECOND, false, false);
        term(current, TermName.THIRD, false, false);

        List<Subject> subjects = subjects(departments);

        User adminUser = user("ADM/001", "admin@meridian.test", "Adaeze Obi", Role.ADMIN);
        User itUser = user("ITS/001", "itsupport@meridian.test", "Femi Adeleke", Role.IT_SUPPORT);
        User teacherUser = user("TCH/001", "teacher@meridian.test", "Chinedu Bello", Role.TEACHER);
        staff(adminUser, staffNo(2026, "MAIN", 1), StaffRole.ADMIN, staffUnits.get("Senate"));
        staff(itUser, staffNo(2026, "MAIN", 2), StaffRole.IT_SUPPORT, staffUnits.get("IT"));
        Staff chinedu = staff(teacherUser, staffNo(2026, "MAIN", 3), StaffRole.TEACHER, departments.get(0));

        List<Staff> teachers = new ArrayList<>();
        teachers.add(chinedu);
        for (int i = 2; i <= TEACHER_COUNT; i++) {
            Department department = departments.get(i % departments.size());
            User user = user(String.format("TCH/%03d", i), "teacher" + i + "@meridian.test",
                    name(i + 7), Role.TEACHER);
            teachers.add(staff(user, staffNo(2026, "MAIN", i + 2), StaffRole.TEACHER, department));
        }

        List<ClassRoom> currentClasses = classes(teachers, true);
        ClassRoom ss2a = currentClasses.stream().filter(c -> c.getName().equals("SS2 A")).findFirst().orElseThrow();
        ClassRoom jss1a = currentClasses.stream().filter(c -> c.getName().equals("JSS1 A")).findFirst().orElseThrow();

        List<Student> students = students(currentClasses, current, ss2a, jss1a, departments);
        int history = enrolmentHistory(students, sessions, current);
        seedPrefects(students);

        List<TeachingAssignment> assignments = assignments(teachers, subjects, currentClasses, current);
        List<TeachingAssignment> gradedAssignments = gradedAssignments(teachers, subjects, currentClasses, current);
        timetableSlots(assignments, first);
        // created last on purpose: the smoke test reads /assignments?page=1 and expects an assignment
        // owned by teacher@meridian.test, in a class that holds student ids 1 and 2
        assignment(chinedu, subject(subjects, "MTH101"), ss2a, current);
        assignment(chinedu, subject(subjects, "PHY101"), ss2a, current);

        seedFeeStructure(first);
        int payments = feePayments(students, first);
        int scores = resultSheets(gradedAssignments, students, first, teachers);
        // approval is what computes averages and class positions, and the seeder writes sheets
        // straight to the table — so run the same computation the approve endpoint runs, otherwise
        // the report card 400s ("no approved results") for every seeded student
        for (TeachingAssignment graded : gradedAssignments) {
            ClassRoom gradedClass = graded.getClassRoom();
            if (gradedClass != null) {
                computeTermReports.compute(first, gradedClass.getId());
            }
        }
        int attendance = attendance(currentClasses, students, first);
        int leaves = leaveRequests(teachers);
        announcements(adminUser);
        seedActivity(adminUser, chinedu, students, ss2a);

        SchoolSettings settings = new SchoolSettings();
        settings.setName("Meridian Demo College");
        settings.setEmail("hello@meridian.test");
        settings.setPhone("+234 800 000 0000");
        settings.setWebsite("https://meridian.test");
        settings.setAddress("12 Learning Way, Lagos");
        settings.setDepartmentsEnabled(true);
        settings.setFeesEnabled(true);
        settings.setCurrentTerm(first);
        schoolSettingsRepository.save(settings);

        clearCaches();

        log.info("""

                ==================== Meridian seed ====================
                 students   {}   ({} classes, {} enrolments, of which {} are history)
                 staff      {}   ({} teachers, admin, IT support)
                 fees       {} payments
                 results    {} scores
                 attendance {} rows
                 leave      {} requests
                 activity   {} entries
                 seeded in  {} ms
                 ------------------------------------------------------
                 admin    ADM/001 / admin@meridian.test
                 IT       ITS/001 / itsupport@meridian.test
                 teacher  TCH/001 / teacher@meridian.test
                 student  2026511001 / student1@meridian.test
                 password Password@123   (all accounts)
                =======================================================
                """,
                studentRepository.count(), currentClasses.size(), enrollmentRepository.count(), history,
                staffRepository.count(), teachers.size(),
                payments, scores, attendance, leaves,
                auditLogRepository.count(),
                System.currentTimeMillis() - started);
    }

    /**
     * A fresh seed invalidates everything a cache may hold. The settings row, the active term and the
     * grade scale are all cached, and Redis outlives a restart: without this, a dev server that boots
     * against a new database keeps serving the previous seed's term and reports the wrong numbers.
     */
    private void clearCaches() {
        for (String name : CacheNames.ALL) {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        }
    }

    // ------------------------------------------------------------------ structure

    private void seedGradeScale() {
        Object[][] rows = {
                {"A1", 75.0, 100.0, "Excellent"},
                {"B2", 70.0, 74.99, "Very good"},
                {"B3", 65.0, 69.99, "Good"},
                {"C4", 60.0, 64.99, "Credit"},
                {"C5", 55.0, 59.99, "Credit"},
                {"C6", 50.0, 54.99, "Credit"},
                {"D7", 45.0, 49.99, "Pass"},
                {"E8", 40.0, 44.99, "Pass"},
                {"F9", 0.0, 39.99, "Fail"},
        };
        for (Object[] row : rows) {
            GradeScale scale = new GradeScale();
            scale.setGrade((String) row[0]);
            scale.setMinScore((Double) row[1]);
            scale.setMaxScore((Double) row[2]);
            scale.setRemark((String) row[3]);
            gradeScale.add(gradeScaleRepository.save(scale));
        }
    }

    private GradeScale gradeFor(double total) {
        return gradeScale.stream()
                .filter(scale -> total >= scale.getMinScore() && total <= scale.getMaxScore())
                .findFirst()
                .orElse(gradeScale.get(gradeScale.size() - 1));
    }

    private List<Department> departments() {
        List<Department> departments = new ArrayList<>();
        String[] codes = {"511", "512", "513", "514"};
        int codeIndex = 0;
        for (String name : List.of("Sciences", "Languages", "Commercial", "Arts")) {
            Department department = new Department();
            department.setName(name);
            department.setCode(codes[codeIndex++]);
            department.setType(com.app.meridian.department.enums.DepartmentType.ACADEMIC);
            departments.add(departmentRepository.save(department));
        }
        return departments;
    }

    /** Units that only group staff: juniors have no department, so their teachers sit in one of these. */
    private java.util.Map<String, Department> staffOnlyDepartments() {
        java.util.Map<String, Department> units = new java.util.LinkedHashMap<>();
        for (String name : List.of("Junior", "IT", "Senate", "School Owner")) {
            units.put(name, departmentRepository.findByNameIgnoreCase(name).orElseGet(() -> {
                Department department = new Department();
                department.setName(name);
                boolean junior = name.equals("Junior");
                if (junior) department.setCode("000");
                department.setType(junior ? com.app.meridian.department.enums.DepartmentType.ACADEMIC
                        : com.app.meridian.department.enums.DepartmentType.STAFF_ONLY);
                return departmentRepository.save(department);
            }));
        }
        return units;
    }

    private AcademicSession session(String label, LocalDate start, LocalDate end, boolean current) {
        AcademicSession session = new AcademicSession();
        session.setLabel(label);
        session.setStartDate(start);
        session.setEndDate(end);
        session.setIsCurrent(current);
        return sessionRepository.save(session);
    }

    private Term term(AcademicSession session, TermName name, boolean active, boolean studentView) {
        Term term = new Term();
        term.setSession(session);
        term.setName(name);
        term.setIsActive(active);
        term.setAllowTeacherSubmission(true);
        term.setAllowStudentView(studentView);
        term.setIsLocked(false);
        return termRepository.save(term);
    }

    private List<Subject> subjects(List<Department> departments) {
        List<Subject> saved = new ArrayList<>();
        for (SubjectSeed seed : SUBJECTS) {
            Department department = departments.stream()
                    .filter(d -> d.getName().equals(seed.department()))
                    .findFirst()
                    .orElse(departments.get(0));
            Subject subject = new Subject();
            subject.setName(seed.name());
            subject.setCode(seed.code());
            subject.setLevel(seed.level());
            subject.setDepartment(department);
            saved.add(subjectRepository.save(subject));
        }
        return saved;
    }

    private Subject subject(List<Subject> subjects, String code) {
        return subjects.stream().filter(s -> s.getCode().equals(code)).findFirst().orElseThrow();
    }

    /**
     * Six levels, six arms each — 36 classes. Arms are created F to A so that "SS2 A" is the highest
     * id among the SS2 classes: {@code GET /classes?search=SS2} sorts by id desc, and the documented
     * students must be in the class it returns first.
     */
    private List<ClassRoom> classes(List<Staff> teachers, boolean currentSession) {
        List<ClassRoom> classes = new ArrayList<>();
        String[] arms = {"F", "E", "D", "C", "B", "A"};
        int teacherIndex = 0;
        for (Level level : Level.values()) {
            for (String arm : arms) {
                ClassRoom classRoom = new ClassRoom();
                classRoom.setName(level.name() + " " + arm);
                classRoom.setLevel(level);
                classRoom.setArm(arm);
                // in the current session, leave two classes without a form teacher so the dashboard's
                // "all teachers assigned" subtitle is exercised
                if (currentSession && arm.equals("A") && (level == Level.JSS2 || level == Level.SS3)) {
                    classRoom.setFormTeacher(null);
                } else {
                    classRoom.setFormTeacher(teachers.get(teacherIndex % teachers.size()));
                }
                teacherIndex++;
                classes.add(classRoomRepository.save(classRoom));
            }
        }
        return classes;
    }

    private List<TeachingAssignment> assignments(List<Staff> teachers, List<Subject> subjects,
            List<ClassRoom> classes, AcademicSession session) {
        List<TeachingAssignment> assignments = new ArrayList<>();
        // teacher 1 gets his two assignments at the end of run(), so start from the second teacher
        for (int i = 1; i < teachers.size(); i++) {
            Staff teacher = teachers.get(i);
            ClassRoom firstClass = classes.get((i * 3) % classes.size());
            ClassRoom secondClass = classes.get((i * 5 + 1) % classes.size());
            assignments.add(assignment(teacher, subjects.get(i % subjects.size()), firstClass, session));
            assignments.add(assignment(teacher, subjects.get((i + 3) % subjects.size()), secondClass, session));
        }
        return assignments;
    }

    private void timetableSlots(List<TeachingAssignment> assignments, Term term) {
        DayOfWeek[] days = DayOfWeek.values();
        LocalTime[] starts = {LocalTime.of(8, 0), LocalTime.of(10, 0), LocalTime.of(12, 0), LocalTime.of(14, 0)};
        String[] rooms = {"Hall A", "Hall B", "Lab 1", "Lab 2", "Room 12"};
        for (int i = 0; i < Math.min(40, assignments.size()); i++) {
            TeachingAssignment assignment = assignments.get(i);
            LocalTime start = starts[i % starts.length];
            TimetableSlot slot = new TimetableSlot();
            slot.setAssignment(assignment);
            slot.setTerm(term);
            slot.setDayOfWeek(days[i % days.length]);
            slot.setStartTime(start);
            slot.setEndTime(start.plusHours(1));
            slot.setRoom(rooms[i % rooms.length]);
            timetableSlotRepository.save(slot);
        }
    }

    // ------------------------------------------------------------------ people

    private List<Student> students(List<ClassRoom> classes, AcademicSession session, ClassRoom ss2a,
            ClassRoom jss1a, List<Department> departments) {
        List<Student> students = new ArrayList<>();
        java.util.Map<String, Integer> serials = new java.util.HashMap<>();

        // the three accounts in SEEDED-CREDENTIALS.md, created first so their ids are 1, 2, 3
        // admission numbers: year + department code + serial in that department, e.g. 2026511001
        students.add(student(admissionNo(session, departments, 1, serials), departments.get(0), session,
                "student1@meridian.test", "Amaka Nwosu", Gender.FEMALE,
                ss2a, LocalDate.of(2010, 4, 12), "Ngozi Nwosu", StudentStatus.ACTIVE));
        students.add(student(admissionNo(session, departments, 2, serials), departments.get(1), session,
                "student2@meridian.test", "Tunde Salami", Gender.MALE,
                ss2a, LocalDate.of(2010, 1, 30), "Bola Salami", StudentStatus.ACTIVE));
        students.add(student(admissionNo(session, departments, 3, serials), departments.get(2), session,
                "student3@meridian.test", "Grace Eze", Gender.FEMALE,
                jss1a, LocalDate.of(2013, 9, 5), "Obinna Eze", StudentStatus.ACTIVE));

        for (int i = 4; i <= STUDENT_COUNT; i++) {
            ClassRoom classRoom = classes.get((i - 4) % classes.size());
            StudentStatus status = StudentStatus.ACTIVE;
            if (i > STUDENT_COUNT - 24) {
                status = StudentStatus.GRADUATED;
            } else if (i > STUDENT_COUNT - 48) {
                status = StudentStatus.SUSPENDED;
            }
            String fullName = name(i * 3 + 1);
            // a real school is never a perfect 50/50 split; this lands around 48/52
            Gender gender = (i * 7) % 100 < 48 ? Gender.MALE : Gender.FEMALE;
            students.add(student(admissionNo(session, departments, i, serials),
                    departments.get((i - 1) % departments.size()), session, "student" + i + "@meridian.test",
                    fullName, gender, classRoom, dob(i), guardian(i, fullName), status));
        }
        return students;
    }

    private void seedPrefects(List<Student> students) {
        Set<Long> assigned = new HashSet<>();
        prefectAssignmentRepository.findAll().stream()
                .map(assignment -> assignment.getStudentId())
                .forEach(assigned::add);

        for (PrefectPost.Section section : PrefectPost.Section.values()) {
            boolean junior = section == PrefectPost.Section.JUNIOR;
            List<Student> eligible = students.stream()
                    .filter(student -> student.getStatus() == StudentStatus.ACTIVE)
                    .filter(student -> student.getCurrentClass() != null)
                    .filter(student -> student.getCurrentClass().getLevel().name().startsWith("J") == junior)
                    .toList();

            for (String title : PREFECT_TITLES) {
                PrefectPost post = prefectPostRepository.findBySectionAndTitleIgnoreCase(section, title)
                        .orElseGet(() -> {
                            PrefectPost newPost = new PrefectPost();
                            newPost.setTitle(title);
                            newPost.setSection(section);
                            return prefectPostRepository.save(newPost);
                        });
                List<PrefectAssignment> currentAssignments = prefectAssignmentRepository.findByPostId(post.getId());
                if (!currentAssignments.isEmpty()) {
                    currentAssignments.stream().map(assignment -> assignment.getStudentId()).forEach(assigned::add);
                    continue;
                }

                Student holder = eligible.stream()
                        .filter(student -> !assigned.contains(student.getId()))
                        .filter(student -> !title.endsWith("Head Boy") || student.getGender() == Gender.MALE)
                        .filter(student -> !title.endsWith("Head Girl") || student.getGender() == Gender.FEMALE)
                        .findFirst()
                        .orElse(null);
                if (holder != null) {
                    PrefectAssignment assignment = new PrefectAssignment();
                    assignment.setPost(post);
                    assignment.setStudentId(holder.getId());
                    prefectAssignmentRepository.save(assignment);
                    assigned.add(holder.getId());
                }
            }
        }
    }

    /** Student {@code i} belongs to department (i-1) mod 4; the serial counts up inside each department. */
    private String admissionNo(AcademicSession session, List<Department> departments, int i,
            java.util.Map<String, Integer> serials) {
        Department department = departments.get((i - 1) % departments.size());
        int serial = serials.merge(department.getCode(), 1, Integer::sum);
        return "%d%s%03d".formatted(yearOf(session), department.getCode(), serial);
    }

    private Student student(String studentNo, Department department, AcademicSession session, String email,
            String fullName, Gender gender, ClassRoom classRoom, LocalDate dob, String guardianName,
            StudentStatus status) {
        User user = user(studentNo, email, fullName, Role.STUDENT);
        Student student = new Student();
        student.setUser(user);
        student.setStudentNo(studentNo);
        student.setDepartment(department);
        student.setAdmissionYear(yearOf(session));
        student.setNationality("Nigerian");
        com.app.meridian.student.StudentGuardian parent = new com.app.meridian.student.StudentGuardian();
        parent.setStudent(student);
        parent.setTitle(com.app.meridian.student.enums.GuardianTitle.GUARDIAN);
        parent.setFullName(guardianName);
        parent.setPhone(phone());
        student.getGuardians().add(parent);
        student.setGender(gender);
        student.setDob(dob);
        student.setPhone(phone());
        student.setGuardianName(guardianName);
        student.setGuardianPhone(phone());
        student.setStatus(status);
        student.setCurrentClass(classRoom);
        studentRepository.save(student);

        Enrollment enrollment = new Enrollment();
        enrollment.setStudent(student);
        enrollment.setClassRoom(classRoom);
        enrollment.setSession(session);
        enrollment.setEnrolledOn(session.getStartDate());
        enrollmentRepository.save(enrollment);
        return student;
    }

    private User user(String identifier, String email, String fullName, Role role) {
        User user = new User();
        user.setIdentifier(identifier);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setRole(role);
        user.setActive(true);
        user.setPasswordHash(passwordHash);
        return userRepository.save(user);
    }

    /** Branch-coded staff number: STF + year + branch code + four-digit serial. */
    private String staffNo(int year, String branchCode, int serial) {
        String normalizedCode = branchCode == null ? "MAIN"
                : branchCode.trim().toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (normalizedCode.isBlank()) normalizedCode = "MAIN";
        return "STF" + year + normalizedCode + String.format(java.util.Locale.ROOT, "%04d", serial);
    }

    private Staff staff(User user, String staffNo, StaffRole role, Department department) {
        Staff staff = new Staff();
        staff.setUser(user);
        staff.setStaffNo(staffNo);
        staff.setStaffRole(role);
        staff.setEmploymentType(EmploymentType.FULL_TIME);
        staff.setPhone(phone());
        staff.setDepartment(department);
        return staffRepository.save(staff);
    }

    private TeachingAssignment assignment(Staff teacher, Subject subject, ClassRoom classRoom,
            AcademicSession session) {
        TeachingAssignment assignment = new TeachingAssignment();
        assignment.setTeacher(teacher);
        assignment.setSubject(subject);
        assignment.setClassRoom(classRoom);
        assignment.setSession(session);
        return assignmentRepository.save(assignment);
    }

    /**
     * Gives every student an enrolment for each session they were at the school, so the trend chart
     * rises instead of being six identical bars: a student in SS3 today started JSS1 six years ago and
     * therefore has six enrolments, one in JSS1 today has one.
     *
     * <p>
     * The historic rows point at the student's <b>current</b> class, because {@code classrooms.name} is
     * globally unique — the schema cannot hold an "SS2 A" for 2023 and another for 2026. The chart only
     * counts students per session, so the class on a historic row is bookkeeping; if you ever want true
     * per-session class history, that unique constraint has to become (name, session_id).
     */
    private int enrolmentHistory(List<Student> students, List<AcademicSession> sessions,
            AcademicSession current) {
        int currentYear = yearOf(current);
        int rows = 0;
        for (Student student : students) {
            ClassRoom classRoom = student.getCurrentClass();
            if (classRoom == null || classRoom.getLevel() == null) {
                continue;
            }
            int startYear = currentYear - classRoom.getLevel().ordinal();
            for (AcademicSession session : sessions) {
                int year = yearOf(session);
                if (year < startYear || year >= currentYear) {
                    continue; // before they joined, or the current session they already have
                }
                Enrollment enrollment = new Enrollment();
                enrollment.setStudent(student);
                enrollment.setClassRoom(classRoom);
                enrollment.setSession(session);
                enrollment.setEnrolledOn(session.getStartDate());
                enrollmentRepository.save(enrollment);
                rows++;
            }
        }
        return rows;
    }

    private static int yearOf(AcademicSession session) {
        String label = session.getLabel();
        if (label != null && label.length() >= 4) {
            try {
                return Integer.parseInt(label.substring(0, 4));
            } catch (NumberFormatException ignored) {
                // fall through
            }
        }
        return session.getStartDate() == null ? 0 : session.getStartDate().getYear();
    }

    // ------------------------------------------------------------------ records

    /** What each class level owes for the first term, so balances and part payments have something to measure. */
    private void seedFeeStructure(Term term) {
        for (com.app.meridian.classroom.enums.Level level : com.app.meridian.classroom.enums.Level.values()) {
            com.app.meridian.feePayment.FeeStructure fee = new com.app.meridian.feePayment.FeeStructure();
            fee.setTerm(term);
            fee.setLevel(level);
            fee.setAmount(java.math.BigDecimal.valueOf(level.name().startsWith("JSS") ? 120_000L : 160_000L)
                    .setScale(2));
            feeStructureRepository.save(fee);
        }
    }

    /**
     * A believable spread for the first term: roughly 60% paid in full, 25% part-paid (some in two
     * instalments) and the rest owing everything, so every box on Fee Management has a number.
     */
    private int feePayments(List<Student> students, Term term) {
        int payments = 0;
        int receipt = 1;
        for (int i = 0; i < students.size(); i++) {
            Student student = students.get(i);
            if (student.getStatus() != StudentStatus.ACTIVE || i % 100 >= PAID_PERCENT
                    || student.getCurrentClass() == null) {
                continue;
            }
            boolean junior = student.getCurrentClass().getLevel().name().startsWith("JSS");
            long fee = junior ? 120_000L : 160_000L;
            boolean full = i % 100 < 60;
            long first = full ? fee : Math.round(fee * (0.5 + random.nextInt(20) / 100.0) / 500.0) * 500L;
            payments += seedPayment(student, term, first, receipt++);
            if (!full && i % 3 == 0) {
                long second = Math.round((fee - first) * 0.5 / 500.0) * 500L;
                if (second > 0) {
                    payments += seedPayment(student, term, second, receipt++);
                }
            }
        }
        return payments;
    }

    private int seedPayment(Student student, Term term, long naira, int receipt) {
        FeePayment payment = new FeePayment();
        payment.setAmount(java.math.BigDecimal.valueOf(naira).setScale(2));
        payment.setPaidOn(term.getSession().getStartDate().plusDays(random.nextInt(60)));
        payment.setReference(String.format("RCPT-2026-%05d", receipt));
        payment.setStudent(student);
        payment.setTerm(term);
        feePaymentRepository.save(payment);
        return 1;
    }

    /**
     * Assignments whose classes get result sheets: SS3 A (six subjects) and SS1 B (three), each with
     * its own teacher so the sheets belong to different accounts when you log in as a teacher.
     */
    private List<TeachingAssignment> gradedAssignments(List<Staff> teachers, List<Subject> subjects,
            List<ClassRoom> classes, AcademicSession session) {
        List<TeachingAssignment> made = new ArrayList<>();
        made.addAll(pairUp(teachers, subjects, classes, session, "SS3 A", 6, 20));
        made.addAll(pairUp(teachers, subjects, classes, session, "SS1 B", 3, 30));
        return made;
    }

    private List<TeachingAssignment> pairUp(List<Staff> teachers, List<Subject> subjects,
            List<ClassRoom> classes, AcademicSession session, String className, int count, int teacherStart) {
        ClassRoom classRoom = classes.stream().filter(c -> c.getName().equals(className)).findFirst().orElseThrow();
        List<TeachingAssignment> made = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            made.add(assignment(teachers.get((teacherStart + i) % teachers.size()),
                    subjects.get(i % subjects.size()), classRoom, session));
        }
        return made;
    }

    /**
     * One result sheet per graded assignment, in every status the workflow has, so the approval screen
     * and the student portal both have something real. Deliberately not SS2 A: the smoke test asserts
     * that the documented student sees exactly one approved subject after it approves one.
     */
    private int resultSheets(List<TeachingAssignment> gradedAssignments, List<Student> students, Term term,
            List<Staff> teachers) {
        List<ResultSheetStatus> statuses = List.of(
                ResultSheetStatus.APPROVED, ResultSheetStatus.APPROVED, ResultSheetStatus.APPROVED,
                ResultSheetStatus.PENDING, ResultSheetStatus.PENDING, ResultSheetStatus.DRAFT,
                ResultSheetStatus.REJECTED, ResultSheetStatus.PENDING, ResultSheetStatus.APPROVED);

        int scores = 0;
        int index = 0;
        for (TeachingAssignment assignment : gradedAssignments) {
            ResultSheetStatus status = statuses.get(index % statuses.size());
            String className = assignment.getClassRoom().getName().replace(" ", "");
            ResultSheet sheet = new ResultSheet();
            sheet.setCode(String.format("RES-%s-%03d", className, index + 1));
            sheet.setAssignment(assignment);
            sheet.setTerm(term);
            sheet.setStatus(status);
            sheet.setSubmittedBy(assignment.getTeacher());
            if (status != ResultSheetStatus.DRAFT) {
                sheet.setSubmittedAt(LocalDateTime.now().minusDays(3));
            }
            if (status == ResultSheetStatus.APPROVED || status == ResultSheetStatus.REJECTED) {
                sheet.setReviewedBy(teachers.get(0));
                sheet.setReviewedAt(LocalDateTime.now().minusDays(2));
            }
            if (status == ResultSheetStatus.REJECTED) {
                sheet.setRejectionReason("Scores for three students look transposed - please check and resubmit");
            }
            resultSheetRepository.save(sheet);

            for (Student student : students) {
                if (student.getCurrentClass() == null
                        || !student.getCurrentClass().getName().equals(assignment.getClassRoom().getName())) {
                    continue;
                }
                double ca = 18 + random.nextInt(23);   // out of 40
                double exam = 22 + random.nextInt(39); // out of 60
                double total = ca + exam;
                Score score = new Score();
                score.setSheet(sheet);
                score.setStudent(student);
                score.setCa(ca);
                score.setExam(exam);
                score.setTotal(total);
                score.setGrade(gradeFor(total));
                score.setRemark(gradeFor(total).getRemark());
                scoreRepository.save(score);
                scores++;
            }
            index++;
        }
        return scores;
    }

    /** Today's register for three classes: mostly present, a few absent, a few late. */
    private int attendance(List<ClassRoom> classes, List<Student> students, Term term) {
        LocalDate today = LocalDate.now();
        List<String> marked = List.of("SS3 A", "SS1 B", "JSS2 C");
        int rows = 0;
        for (Student student : students) {
            if (student.getCurrentClass() == null || !marked.contains(student.getCurrentClass().getName())) {
                continue;
            }
            int roll = random.nextInt(100);
            AttendanceStatus status = roll < 85 ? AttendanceStatus.PRESENT
                    : roll < 93 ? AttendanceStatus.ABSENT
                            : AttendanceStatus.LATE;
            Attendance attendance = new Attendance();
            attendance.setStudent(student);
            attendance.setTerm(term);
            attendance.setDate(today);
            attendance.setStatus(status);
            attendanceRepository.save(attendance);
            rows++;
        }
        return rows;
    }

    private int leaveRequests(List<Staff> teachers) {
        LocalDate today = LocalDate.now();
        int made = 0;
        // exactly two staff on approved leave that covers today: the "2 on leave" card
        made += leave(teachers.get(3), today.minusDays(1), today.plusDays(2), LeaveStatus.APPROVED,
                "Family wedding outside Lagos");
        made += leave(teachers.get(7), today, today.plusDays(4), LeaveStatus.APPROVED,
                "Recovering from malaria, doctor advised rest");
        // decided, in the past
        made += leave(teachers.get(11), today.minusDays(30), today.minusDays(25), LeaveStatus.APPROVED,
                "Annual leave");
        made += leave(teachers.get(15), today.minusDays(18), today.minusDays(16), LeaveStatus.APPROVED,
                "Bereavement");
        made += leave(teachers.get(19), today.minusDays(9), today.minusDays(8), LeaveStatus.REJECTED,
                "Requested during examinations week");
        // waiting on the admin
        for (int i = 0; i < 5; i++) {
            made += leave(teachers.get(20 + i * 4), today.plusDays(5 + i), today.plusDays(8 + i),
                    LeaveStatus.PENDING, "Personal matters to attend to in the village");
        }
        made += leave(teachers.get(40), today.plusDays(20), today.plusDays(22), LeaveStatus.REJECTED,
                "Clashes with the resumption date");
        return made;
    }

    private int leave(Staff staff, LocalDate from, LocalDate to, LeaveStatus status, String reason) {
        LeaveRequest request = new LeaveRequest();
        request.setStaff(staff);
        request.setFromDate(from);
        request.setToDate(to);
        request.setStatus(status);
        request.setReason(reason);
        leaveRequestRepository.save(request);
        return 1;
    }

    private void announcements(User author) {
        Object[][] rows = {
                {"Welcome to the new session",
                        "First term results are now open for teacher submission. Please have your scores in by the end of week six.",
                        AnnouncementAudience.ALL},
                {"Staff briefing — Monday 8am",
                        "All teachers should submit their result sheets before the end of the week. The bursary will present the fees report.",
                        AnnouncementAudience.TEACHER},
                {"Mid-term break",
                        "School closes on Friday and reopens the following Wednesday. Boarding students should be picked up by 2pm.",
                        AnnouncementAudience.ALL},
                {"Inter-house sports trials",
                        "Trials for the inter-house sports hold every Thursday on the main field. Bring your house colours.",
                        AnnouncementAudience.STUDENT},
                {"PTA meeting",
                        "The termly PTA meeting holds in the assembly hall. Fee statements will be available at the door.",
                        AnnouncementAudience.ALL},
        };
        for (Object[] row : rows) {
            Announcement announcement = new Announcement();
            announcement.setTitle((String) row[0]);
            announcement.setContent((String) row[1]);
            announcement.setAudience((AnnouncementAudience) row[2]);
            announcement.setCreatedBy(author);
            announcementRepository.save(announcement);
        }
    }

    /**
     * The admin "Recent Activity" timeline, backdated so the panel shows a spread of times instead of
     * a dozen rows stamped with the boot time.
     */
    private void seedActivity(User admin, Staff chinedu, List<Student> students, ClassRoom ss2a) {
        LocalDateTime now = LocalDateTime.now();
        Student latest = students.get(students.size() - 1);
        auditLog(admin, "STUDENT_ENROLLED", "Enrollment", null,
                latest.getUser().getFullName() + " enrolled in "
                        + (latest.getCurrentClass() == null ? "a class" : latest.getCurrentClass().getName()),
                now.minusMinutes(10));
        auditLog(admin, "RESULT_SHEET_APPROVED", "ResultSheet", null,
                "Approved Mathematics SS3 A", now.minusMinutes(48));
        auditLog(admin, "FEE_PAYMENT_RECORDED", "FeePayment", null,
                "Payment of 150000 for 2026512001", now.minusHours(2));
        auditLog(chinedu.getUser(), "LEAVE_REQUESTED", "LeaveRequest", null,
                "Chinedu Bello requested 3 days of leave", now.minusHours(3));
        auditLog(admin, "RESULT_SHEETS_BULK_APPROVED", "ResultSheet", null,
                "12 result sheets approved", now.minusHours(5));
        auditLog(admin, "SETTINGS_UPDATED", "SchoolSettings", null,
                "School settings updated", now.minusHours(8));
        auditLog(admin, "STUDENTS_PROMOTED", "Enrollment", null,
                "348 students promoted to the next class", now.minusHours(26));
        auditLog(admin, "LEAVE_APPROVED", "LeaveRequest", null,
                "Approved 2 day leave for Ngozi Eze", now.minusHours(30));
        auditLog(admin, "RESULT_SHEET_REJECTED", "ResultSheet", null,
                "Rejected RES-SS1B-001: scores look transposed", now.minusDays(2));
        auditLog(admin, "MODULES_UPDATED", "SchoolSettings", null,
                "departments=true, fees=true", now.minusDays(3));
        auditLog(admin, "RESULT_SHEET_SUBMITTED", "ResultSheet", null,
                "Submitted Physics SS3 A", now.minusDays(4));
        auditLog(admin, "STUDENT_ENROLLED", "Enrollment", null,
                "Grace Eze enrolled in JSS1 A", now.minusDays(6));
    }

    private void auditLog(User actor, String action, String entityType, Long entityId, String summary,
            LocalDateTime at) {
        AuditLog entry = new AuditLog();
        entry.setActor(actor);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setSummary(summary);
        // @CreatedDate stamps the row with "now" on insert, so the timestamp is written afterwards —
        // a plain update of the two audit columns, portable across H2 and Postgres.
        Long id = auditLogRepository.saveAndFlush(entry).getId();
        entityManager.createQuery("update AuditLog a set a.createdAt = :at, a.updatedAt = :at where a.id = :id")
                .setParameter("at", at)
                .setParameter("id", id)
                .executeUpdate();
    }

    // ------------------------------------------------------------------ text helpers

    private String name(int seed) {
        String first = FIRST_NAMES[Math.floorMod(seed, FIRST_NAMES.length)];
        String last = LAST_NAMES[Math.floorMod(seed * 7 + 3, LAST_NAMES.length)];
        return first + " " + last;
    }

    private String guardian(int seed, String studentName) {
        String surname = studentName.substring(studentName.indexOf(' ') + 1);
        return FIRST_NAMES[Math.floorMod(seed * 11, FIRST_NAMES.length)] + " " + surname;
    }

    private String phone() {
        return String.format("+234 80%d %03d %04d", random.nextInt(10), random.nextInt(1000), random.nextInt(10000));
    }

    private LocalDate dob(int seed) {
        int year = 2008 + Math.floorMod(seed, 6);
        int month = 1 + Math.floorMod(seed * 5, 12);
        int day = 1 + Math.floorMod(seed * 13, 28);
        return LocalDate.of(year, month, day);
    }
}
