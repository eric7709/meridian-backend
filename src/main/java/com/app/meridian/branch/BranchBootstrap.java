package com.app.meridian.branch;

import com.app.meridian.user.UserRepository;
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
        branches.findByNameIgnoreCase("Lekki Campus").orElseGet(() -> {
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
            return branches.save(b);
        });
        Branch lekki = branches.findByNameIgnoreCase("Lekki Campus").orElseThrow();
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
    }
}
