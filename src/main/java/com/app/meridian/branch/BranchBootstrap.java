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
            return branches.save(b);
        });
        em.createQuery("update User u set u.branchId = :id where u.branchId is null and u.role <> :sa")
                .setParameter("id", main.getId()).setParameter("sa", Role.SUPERADMIN).executeUpdate();
        em.createQuery("update ClassRoom c set c.branchId = :id where c.branchId is null")
                .setParameter("id", main.getId()).executeUpdate();
        em.createQuery("update FeeStructure f set f.branchId = :id where f.branchId is null")
                .setParameter("id", main.getId()).executeUpdate();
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
