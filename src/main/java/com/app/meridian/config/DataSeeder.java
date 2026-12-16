package com.app.meridian.config;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.app.meridian.academicSession.AcademicSession;
import com.app.meridian.academicSession.AcademicSessionRepository;
import com.app.meridian.branch.Branch;
import com.app.meridian.branch.BranchRepository;
import com.app.meridian.cache.CacheNames;
import com.app.meridian.classroom.ClassRoom;
import com.app.meridian.classroom.ClassRoomRepository;
import com.app.meridian.classroom.enums.Level;
import com.app.meridian.department.Department;
import com.app.meridian.department.DepartmentRepository;
import com.app.meridian.enrollment.Enrollment;
import com.app.meridian.enrollment.EnrollmentRepository;
import com.app.meridian.gradeScale.GradeScale;
import com.app.meridian.gradeScale.GradeScaleRepository;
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
import com.app.meridian.term.TermRepository;
import com.app.meridian.term.enums.TermName;
import com.app.meridian.termReport.services.ComputeTermReports;
import com.app.meridian.user.User;
import com.app.meridian.user.UserRepository;
import com.app.meridian.user.enums.Role;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Seeds a small, predictable school for development (dev/profile only):
 *
 * <ul>
 * <li>one super admin ({@code superadmin@meridian.com}), who belongs to no branch,</li>
 * <li>two branches, Ejigbo and Lekki,</li>
 * <li>per branch: one branch admin, {@value #TEACHERS_PER_BRANCH} teachers, one class with
 * {@value #STUDENTS_PER_BRANCH} students, and three result sheets — one approved, one pending, one
 * rejected.</li>
 * </ul>
 *
 * Plus the reference data the app cannot work without: a grade scale, departments, the current session
 * and first term, three subjects, and the school settings. Nothing else is seeded — no fees, attendance,
 * leave, announcements, prefects, timetable or activity log.
 *
 * <p>
 * Both branches are built by the same code path, so a Lekki record has exactly the same shape as an
 * Ejigbo one. Class names are unique across the whole school (the schema has a single unique index on
 * {@code classrooms.name}), which is why each branch gets its own arm: "JSS1 A" and "JSS1 B".
 *
 * <p>
 * <b>Clear and reseed:</b> start the app once with {@code SEED_RESET=true}
 * ({@code meridian.seed.reset=true}). Every table is emptied first, then the seed above is written.
 * Turn it off again afterwards, or the next start wipes your data too. It is refused under the
 * {@code prod} profile.
 *
 * <p>
 * Every account uses the password "Password@123". The hash is computed once and reused.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "meridian.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final String PASSWORD = "Password@123";
    private static final String EMAIL_DOMAIN = "meridian.com";

    private static final int TEACHERS_PER_BRANCH = 10;
    private static final int STUDENTS_PER_BRANCH = 10;

    /** One branch to create. {@code arm} keeps class names unique across branches. */
    private record BranchSeed(String name, String code, String slug, String arm, String address, String phone) {
    }

    private static final List<BranchSeed> BRANCHES = List.of(
            new BranchSeed("Ejigbo", "EJG", "ejigbo", "A", "Ejigbo, Isolo Road", "+234 800 000 0001"),
            new BranchSeed("Lekki", "LEK", "lekki", "B", "Lekki-Epe Expressway", "+234 800 000 0002"));

    /** The three subjects the result sheets are written for. */
    private record SubjectSeed(String name, String code, SubjectLevel level, String department) {
    }

    private static final List<SubjectSeed> SUBJECTS = List.of(
            new SubjectSeed("Mathematics", "MTH101", SubjectLevel.ALL, "Sciences"),
            new SubjectSeed("English Language", "ENG101", SubjectLevel.ALL, "Languages"),
            new SubjectSeed("Computer Science", "CSC101", SubjectLevel.ALL, "Sciences"));

    /** The three sheets each branch gets, one per status the workflow reviews. */
    private static final List<ResultSheetStatus> SHEET_STATUSES = List.of(
            ResultSheetStatus.APPROVED, ResultSheetStatus.PENDING, ResultSheetStatus.REJECTED);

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

    /** Home states and a real local government area in each — every staff profile is filled in completely. */
    private static final String[][] ORIGINS = {
            {"Lagos", "Ikeja"}, {"Ogun", "Abeokuta North"}, {"Oyo", "Ibadan North"}, {"Anambra", "Awka South"},
            {"Kano", "Nassarawa"}, {"Rivers", "Port Harcourt"}, {"Enugu", "Enugu North"}, {"Kwara", "Ilorin West"},
    };
    private static final String[] RELIGIONS = {"Christianity", "Islam"};
    private static final String[] STREETS = {
            "14 Adeola Odeku Street", "7 Bode Thomas Road", "22 Allen Avenue", "3 Admiralty Way",
            "18 Opebi Road", "9 Awolowo Road", "31 Herbert Macaulay Way", "5 Ozumba Mbadiwe Avenue",
    };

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
    private final GradeScaleRepository gradeScaleRepository;
    private final SchoolSettingsRepository schoolSettingsRepository;
    private final ResultSheetRepository resultSheetRepository;
    private final ScoreRepository scoreRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final ComputeTermReports computeTermReports;
    private final CacheManager cacheManager;
    private final JdbcTemplate jdbc;
    private final Environment environment;

    @Value("${meridian.seed.reset:false}")
    private boolean reset;

    @PersistenceContext
    private EntityManager entityManager;

    private final Random random = new Random(20260914L);
    private final List<GradeScale> gradeScale = new ArrayList<>();
    /** Counts staff written so far, to vary origin, religion and address between them. */
    private int staffProfiles;

    /** One bcrypt hash for every seeded account — hashing 50 accounts one by one would be wasted time. */
    private String passwordHash;

    @Override
    @Transactional
    public void run(String... args) {
        if (reset) {
            wipeAllData();
        }
        if (userRepository.count() > 0) {
            log.info("Seed skipped: data already present (start with SEED_RESET=true to clear and reseed)");
            return;
        }
        long started = System.currentTimeMillis();
        passwordHash = passwordEncoder.encode(PASSWORD);

        seedGradeScale();
        List<Department> departments = departments();
        Map<String, Department> staffUnits = staffOnlyDepartments();
        AcademicSession session = session("2026/2027", LocalDate.of(2026, 9, 14), LocalDate.of(2027, 7, 16), true);
        // the second and third terms are added by SessionTermsBackfill once the app is up
        Term first = term(session, TermName.FIRST, true, true);
        List<Subject> subjects = subjects(departments);

        // The super admin belongs to no branch: that is what lets them see and switch between all of them.
        User superAdmin = user("superadmin", "superadmin@" + EMAIL_DOMAIN, "Super Admin", Role.SUPERADMIN, null);
        // ...with a full staff profile like every other administrator, so their profile page has
        // employment details. No branch, so the staff number carries the "MAIN" code.
        staff(superAdmin, staffNo(yearOf(session), "MAIN", 1), StaffRole.ADMIN, staffUnits.get("Senate"));

        Map<String, Integer> admissionSerials = new HashMap<>();
        int teachers = 0;
        int students = 0;
        int sheets = 0;
        int scores = 0;
        int nameSeed = 0;
        for (BranchSeed spec : BRANCHES) {
            Branch branch = saveBranch(spec);
            Long branchId = branch.getId();
            int year = yearOf(session);

            User adminUser = user("ADM/" + spec.code() + "/001", "admin." + spec.slug() + "@" + EMAIL_DOMAIN,
                    spec.name() + " Admin", Role.ADMIN, branchId);
            Staff admin = staff(adminUser, staffNo(year, spec.code(), 1), StaffRole.ADMIN, staffUnits.get("Senate"));

            List<Staff> branchTeachers = new ArrayList<>();
            for (int i = 1; i <= TEACHERS_PER_BRANCH; i++) {
                User teacherUser = user(String.format("TCH/%s/%03d", spec.code(), i),
                        "teacher" + i + "." + spec.slug() + "@" + EMAIL_DOMAIN, name(++nameSeed + 7), Role.TEACHER,
                        branchId);
                branchTeachers.add(staff(teacherUser, staffNo(year, spec.code(), i + 1), StaffRole.TEACHER,
                        departments.get(i % departments.size())));
            }
            teachers += branchTeachers.size();

            ClassRoom classRoom = classRoom(Level.JSS1, spec.arm(), branchId, branchTeachers.get(0));

            List<Student> branchStudents = new ArrayList<>();
            for (int i = 1; i <= STUDENTS_PER_BRANCH; i++) {
                String fullName = name(++nameSeed * 3 + 1);
                Department department = departments.get((i - 1) % departments.size());
                branchStudents.add(student(admissionNo(year, department, admissionSerials), department, session,
                        "student" + i + "." + spec.slug() + "@" + EMAIL_DOMAIN, fullName,
                        i % 2 == 0 ? Gender.MALE : Gender.FEMALE, classRoom, dob(i), guardian(i, fullName),
                        branchId));
            }
            students += branchStudents.size();

            // three assignments (Maths, English, Computer Science), each taught by a different teacher
            for (int s = 0; s < SHEET_STATUSES.size(); s++) {
                Subject subject = subject(subjects, SUBJECTS.get(s).code());
                TeachingAssignment assignment = assignment(branchTeachers.get(s), subject, classRoom, session);
                scores += resultSheet(spec, assignment, branchStudents, first, SHEET_STATUSES.get(s), s + 1, admin);
                sheets++;
            }
            // approval is what computes averages and positions, and the seeder writes sheets straight to
            // the table — run the same computation the approve endpoint runs, or report cards 400
            computeTermReports.compute(first, classRoom.getId());
        }

        SchoolSettings settings = new SchoolSettings();
        settings.setName("Meridian Demo College");
        settings.setEmail("hello@" + EMAIL_DOMAIN);
        settings.setPhone("+234 800 000 0000");
        settings.setWebsite("https://" + EMAIL_DOMAIN);
        settings.setAddress("12 Learning Way, Lagos");
        settings.setDepartmentsEnabled(true);
        settings.setFeesEnabled(true);
        settings.setCurrentTerm(first);
        schoolSettingsRepository.save(settings);

        clearCaches();

        log.info("""

                ==================== Meridian seed ====================
                 branches   {}  (Ejigbo, Lekki)
                 teachers   {}  ({} per branch)
                 students   {}  ({} per branch)
                 results    {} sheets, {} scores  (approved / pending / rejected per branch)
                 seeded in  {} ms
                 ------------------------------------------------------
                 super admin   superadmin@{}
                 branch admins admin.ejigbo@{}  admin.lekki@{}
                 teachers      teacher1.ejigbo@{} ... teacher10.lekki@{}
                 students      student1.ejigbo@{} ... student10.lekki@{}
                 password      Password@123   (all accounts)
                =======================================================
                """,
                BRANCHES.size(), teachers, TEACHERS_PER_BRANCH, students, STUDENTS_PER_BRANCH, sheets, scores,
                System.currentTimeMillis() - started,
                EMAIL_DOMAIN, EMAIL_DOMAIN, EMAIL_DOMAIN, EMAIL_DOMAIN, EMAIL_DOMAIN);
    }

    // ------------------------------------------------------------------ reset

    /**
     * Empties every table so the seed starts from nothing (ids restart at 1). Only runs when
     * {@code meridian.seed.reset} is true, and never under the {@code prod} profile.
     */
    private void wipeAllData() {
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            throw new IllegalStateException("meridian.seed.reset is not allowed under the prod profile");
        }
        String product = jdbc.execute((ConnectionCallback<String>) connection ->
                connection.getMetaData().getDatabaseProductName());
        boolean h2 = product != null && product.toLowerCase(java.util.Locale.ROOT).contains("h2");

        List<String> tables = jdbc.queryForList(
                "select table_name from information_schema.tables where table_type in ('BASE TABLE', 'TABLE') "
                        + "and table_schema = " + (h2 ? "'PUBLIC'" : "current_schema()"),
                String.class);
        tables.removeIf(table -> table.toLowerCase(java.util.Locale.ROOT).startsWith("flyway")
                || table.toLowerCase(java.util.Locale.ROOT).startsWith("databasechangelog"));
        if (tables.isEmpty()) {
            return;
        }
        log.warn("meridian.seed.reset=true: clearing {} tables before seeding. Turn SEED_RESET off afterwards.",
                tables.size());

        if (h2) {
            jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE");
            try {
                for (String table : tables) {
                    jdbc.execute("TRUNCATE TABLE \"" + table + "\" RESTART IDENTITY");
                }
            } finally {
                jdbc.execute("SET REFERENTIAL_INTEGRITY TRUE");
            }
        } else {
            String list = String.join(", ", tables.stream().map(table -> "\"" + table + "\"").toList());
            jdbc.execute("TRUNCATE TABLE " + list + " RESTART IDENTITY CASCADE");
        }
        entityManager.clear();
        clearCaches();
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

    private Branch saveBranch(BranchSeed spec) {
        Branch branch = new Branch();
        branch.setName(spec.name());
        branch.setCode(spec.code());
        branch.setPhone(spec.phone());
        branch.setEmail(spec.slug() + "@" + EMAIL_DOMAIN);
        branch.setAddress(spec.address());
        branch.setCity("Lagos");
        branch.setState("Lagos");
        branch.setCountry("Nigeria");
        branch.setActive(true);
        return branchRepository.save(branch);
    }

    private ClassRoom classRoom(Level level, String arm, Long branchId, Staff formTeacher) {
        ClassRoom classRoom = new ClassRoom();
        classRoom.setName(level.name() + " " + arm);
        classRoom.setLevel(level);
        classRoom.setArm(arm);
        classRoom.setBranchId(branchId);
        classRoom.setFormTeacher(formTeacher);
        return classRoomRepository.save(classRoom);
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

    // ------------------------------------------------------------------ people

    /** Admission number: year + department code + serial inside that department, e.g. 2026511001. */
    private String admissionNo(int year, Department department, Map<String, Integer> serials) {
        int serial = serials.merge(department.getCode(), 1, Integer::sum);
        return "%d%s%03d".formatted(year, department.getCode(), serial);
    }

    private Student student(String studentNo, Department department, AcademicSession session, String email,
            String fullName, Gender gender, ClassRoom classRoom, LocalDate dob, String guardianName,
            Long branchId) {
        User user = user(studentNo, email, fullName, Role.STUDENT, branchId);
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
        student.setStatus(StudentStatus.ACTIVE);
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

    /** {@code branchId} is null only for the super admin. */
    private User user(String identifier, String email, String fullName, Role role, Long branchId) {
        User user = new User();
        user.setIdentifier(identifier);
        user.setEmail(email);
        user.setFullName(fullName);
        user.setRole(role);
        user.setActive(true);
        user.setBranchId(branchId);
        user.setPasswordHash(passwordHash);
        return userRepository.save(user);
    }

    /** Branch-coded staff number: STF + year + branch code + four-digit serial. */
    private String staffNo(int year, String branchCode, int serial) {
        return "STF" + year + branchCode + String.format(java.util.Locale.ROOT, "%04d", serial);
    }

    private Staff staff(User user, String staffNo, StaffRole role, Department department) {
        Staff staff = new Staff();
        staff.setUser(user);
        staff.setStaffNo(staffNo);
        staff.setStaffRole(role);
        staff.setEmploymentType(EmploymentType.FULL_TIME);
        staff.setPhone(phone());
        staff.setDepartment(department);
        // nationality, state/LGA of origin, religion and address — the whole "Employment details" card
        String[] origin = ORIGINS[Math.floorMod(staffProfiles, ORIGINS.length)];
        staff.setNationality("Nigerian");
        staff.setStateOfOrigin(origin[0]);
        staff.setLgaOfOrigin(origin[1]);
        staff.setReligion(RELIGIONS[Math.floorMod(staffProfiles, RELIGIONS.length)]);
        staff.setHomeAddress(STREETS[Math.floorMod(staffProfiles, STREETS.length)] + ", Lagos");
        staffProfiles++;
        return staffRepository.save(staff);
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

    // ------------------------------------------------------------------ results

    /** One result sheet with a score for every student in the class; returns how many scores it wrote. */
    private int resultSheet(BranchSeed spec, TeachingAssignment assignment, List<Student> students, Term term,
            ResultSheetStatus status, int number, Staff reviewer) {
        ResultSheet sheet = new ResultSheet();
        sheet.setCode(String.format("RES-%s-%s-%03d", spec.code(),
                assignment.getClassRoom().getName().replace(" ", ""), number));
        sheet.setAssignment(assignment);
        sheet.setTerm(term);
        sheet.setStatus(status);
        sheet.setSubmittedBy(assignment.getTeacher());
        sheet.setSubmittedAt(LocalDateTime.now().minusDays(3));
        if (status == ResultSheetStatus.APPROVED || status == ResultSheetStatus.REJECTED) {
            sheet.setReviewedBy(reviewer);
            sheet.setReviewedAt(LocalDateTime.now().minusDays(2));
        }
        if (status == ResultSheetStatus.REJECTED) {
            sheet.setRejectionReason("Scores for three students look transposed - please check and resubmit");
        }
        resultSheetRepository.save(sheet);

        int written = 0;
        for (Student student : students) {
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
            written++;
        }
        return written;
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
