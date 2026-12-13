package com.app.meridian.branch;

import com.app.meridian.user.UserRepository;
import com.app.meridian.staff.Staff;
import com.app.meridian.staff.StaffRepository;
import com.app.meridian.staff.enums.EmploymentType;
import com.app.meridian.staff.enums.StaffRole;
import com.app.meridian.department.Department;
import com.app.meridian.department.DepartmentRepository;
import com.app.meridian.department.enums.DepartmentType;
import java.time.Year;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.app.meridian.user.User;
import com.app.meridian.user.enums.Role;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Runs after the seeders: puts unassigned rows in "Main" and creates the first superadmin. */
@Component
@RequiredArgsConstructor
public class BranchBootstrap {
    private final BranchRepository branches;
    private final UserRepository users;
    private final StaffRepository staffRepository;
    private final DepartmentRepository departments;
    private final PasswordEncoder encoder;
    private final EntityManager em;
    @org.springframework.beans.factory.annotation.Value("${meridian.superadmin.password:}")
    private String password;

    private final org.springframework.jdbc.core.JdbcTemplate jdbc;
    @org.springframework.beans.factory.annotation.Value("${spring.jpa.hibernate.ddl-auto:}")
    private String ddlAuto;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void run() {
        // Hibernate "update" never changes old constraints, so remove the outdated ones (PostgreSQL / H2).
        if ("update".equals(ddlAuto)) {
            jdbc.execute("ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check");
            jdbc.execute("ALTER TABLE fee_structures DROP CONSTRAINT IF EXISTS uk_fee_structures_term_level");
        }
        // The "Lekki Campus" demo branch is seeded on a brand-new install only. Seeding it on every
        // start would bring a deleted branch back the next time the server restarts.
        boolean freshInstall = branches.findByNameIgnoreCase("Main").isEmpty();
        Branch main = branches.findByNameIgnoreCase("Main").orElseGet(() -> {
            Branch b = new Branch();
            b.setName("Main");
            b.setCode("MAIN");
            return branches.save(b);
        });
        if (main.getCode() == null || main.getCode().isBlank()) {
            main.setCode("MAIN");
            main = branches.save(main);
        }
        if (freshInstall) {
            Branch b = new Branch();
            b.setName("Lekki Campus");
            b.setCode("LEK");
            b.setPhone("+234 800 000 0000");
            b.setEmail("lekki@meridian.example");
            b.setAddress("Lekki-Epe Expressway");
            b.setCity("Lagos");
            b.setState("Lagos");
            b.setCountry("Nigeria");
            b.setActive(true);
            branches.save(b);
        }
        Branch lekki = branches.findByNameIgnoreCase("Lekki Campus").orElse(null);
        em.createQuery("update User u set u.branchId = :id where u.branchId is null and u.role <> :sa")
                .setParameter("id", main.getId()).setParameter("sa", Role.SUPERADMIN).executeUpdate();
        em.createQuery("update ClassRoom c set c.branchId = :id where c.branchId is null")
                .setParameter("id", main.getId()).executeUpdate();
        em.createQuery("update FeeStructure f set f.branchId = :id where f.branchId is null")
                .setParameter("id", main.getId()).executeUpdate();
        em.createQuery("update PrefectAssignment a set a.branchId = :id where a.branchId is null")
                .setParameter("id", main.getId()).executeUpdate();
        // Give the demo branch a small, deterministic sample of existing school data so
        // switching branches immediately shows a different dataset. Never move it again
        // once Lekki already owns a class/student.
        if (lekki != null) {
            Long lekkiClasses = em.createQuery("select count(c) from ClassRoom c where c.branchId = :id", Long.class)
                    .setParameter("id", lekki.getId()).getSingleResult();
            if (lekkiClasses == 0) {
                var classIds = em.createQuery("select c.id from ClassRoom c order by c.id", Long.class)
                        .setMaxResults(1).getResultList();
                if (!classIds.isEmpty()) em.createQuery("update ClassRoom c set c.branchId = :branch where c.id = :id")
                        .setParameter("branch", lekki.getId()).setParameter("id", classIds.get(0)).executeUpdate();
            }
            Long lekkiStudents = em.createQuery("select count(s) from Student s where s.user.branchId = :id", Long.class)
                    .setParameter("id", lekki.getId()).getSingleResult();
            if (lekkiStudents == 0) {
                var studentUserIds = em.createQuery("select s.user.id from Student s order by s.id", Long.class)
                        .setMaxResults(1).getResultList();
                if (!studentUserIds.isEmpty()) em.createQuery("update User u set u.branchId = :branch where u.id = :id")
                        .setParameter("branch", lekki.getId()).setParameter("id", studentUserIds.get(0)).executeUpdate();
            }
        }
        Long existing = em.createQuery("select count(u) from User u where u.role = :sa", Long.class)
                .setParameter("sa", Role.SUPERADMIN).getSingleResult();
        if (existing == 0 && !password.isBlank()) {
            User u = new User();
            u.setIdentifier("superadmin");
            u.setEmail("superadmin@meridian.local");
            u.setFullName("Super Admin");
            u.setPasswordHash(encoder.encode(password));
            u.setRole(Role.SUPERADMIN);
            u.setActive(true);
            users.save(u);
        }

        // Convert legacy seed numbers (e.g. STF2026001) to the current branch-coded
        // format for every existing staff record, including records in other branches.
        migrateStaffNumbers();

        // Superadmins are not assigned to a branch, but they still have a complete
        // staff/employment record so the profile uses persisted data like other users.
        for (User superadmin : users.findAdministratorsAcrossAllBranches()) {
            if (superadmin.getRole() != Role.SUPERADMIN || staffRepository.findByUserId(superadmin.getId()).isPresent()) {
                continue;
            }
            Department administration = departments.findByNameIgnoreCase("Administration").orElseGet(() -> {
                Department department = new Department();
                department.setName("Administration");
                department.setType(DepartmentType.STAFF_ONLY);
                return departments.save(department);
            });
            Staff staff = new Staff();
            staff.setUser(superadmin);
            staff.setStaffNo(nextSuperAdminStaffNo("MAIN"));
            staff.setStaffRole(StaffRole.ADMIN);
            staff.setEmploymentType(EmploymentType.FULL_TIME);
            staff.setPhone("+234 800 000 0000");
            staff.setDepartment(administration);
            staffRepository.save(staff);
        }
    }

    private void migrateStaffNumbers() {
        var rows = jdbc.queryForList("""
                select s.id, s.staff_no, coalesce(b.code, 'MAIN') as branch_code
                from staff s
                left join users u on u.id = s.user_id
                left join branches b on b.id = u.branch_id
                order by s.id
                """);
        Pattern legacyYear = Pattern.compile("^STF(\\d{4})", Pattern.CASE_INSENSITIVE);
        Pattern currentNumber = Pattern.compile("^STF(\\d{4})([A-Z0-9]+)(\\d{4})$", Pattern.CASE_INSENSITIVE);
        java.util.Map<String, Integer> highestByGroup = new java.util.HashMap<>();
        java.util.List<java.util.Map<String, Object>> legacyRows = new java.util.ArrayList<>();

        for (var row : rows) {
            String existing = row.get("staff_no") == null ? "" : row.get("staff_no").toString().trim();
            String branchCode = row.get("branch_code") == null ? "MAIN" : row.get("branch_code").toString();
            branchCode = branchCode.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (branchCode.isBlank()) branchCode = "MAIN";
            Matcher current = currentNumber.matcher(existing);
            if (current.matches() && current.group(2).equalsIgnoreCase(branchCode)) {
                String group = current.group(1) + branchCode;
                int serial = Integer.parseInt(current.group(3));
                highestByGroup.merge(group, serial, Math::max);
            } else {
                legacyRows.add(row);
            }
        }

        // Move only legacy values out of the unique index before assigning their new numbers.
        for (var row : legacyRows) {
            Long id = ((Number) row.get("id")).longValue();
            jdbc.update("update staff set staff_no = ? where id = ?", "__STAFF_MIGRATION__" + id, id);
        }
        for (var row : legacyRows) {
            Long id = ((Number) row.get("id")).longValue();
            String existing = row.get("staff_no") == null ? "" : row.get("staff_no").toString().trim();
            String branchCode = row.get("branch_code") == null ? "MAIN" : row.get("branch_code").toString();
            branchCode = branchCode.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (branchCode.isBlank()) branchCode = "MAIN";
            Matcher yearMatch = legacyYear.matcher(existing);
            int year = yearMatch.find() ? Integer.parseInt(yearMatch.group(1)) : Year.now().getValue();
            String group = year + branchCode;
            int serial = highestByGroup.getOrDefault(group, 0) + 1;
            highestByGroup.put(group, serial);
            String next = "STF" + group + String.format(Locale.ROOT, "%04d", serial);
            jdbc.update("update staff set staff_no = ? where id = ?", next, id);
        }
    }

    private String nextSuperAdminStaffNo(String branchCode) {
        String code = branchCode.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        String prefix = "STF" + Year.now().getValue() + code;
        Pattern pattern = Pattern.compile("^" + Pattern.quote(prefix) + "(\\d+)$", Pattern.CASE_INSENSITIVE);
        int highest = 0;
        for (String value : jdbc.queryForList("select staff_no from staff where upper(staff_no) like upper(?)", String.class, prefix + "%")) {
            Matcher matcher = pattern.matcher(value == null ? "" : value.trim());
            if (matcher.matches()) highest = Math.max(highest, Integer.parseInt(matcher.group(1)));
        }
        return prefix + String.format(Locale.ROOT, "%04d", highest + 1);
    }
}
