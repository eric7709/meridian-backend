package com.app.meridian.department;

import com.app.meridian.department.enums.DepartmentType;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Ensures the standard school units exist on first startup without duplicating admin-created rows. */
@Component
@RequiredArgsConstructor
public class DefaultDepartmentSeeder implements ApplicationRunner {
    private final DepartmentRepository departmentRepository;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (departmentRepository.findByNameIgnoreCase("Junior") .isEmpty()) {
            Department junior = new Department();
            junior.setName("Junior");
            if (!departmentRepository.existsByCode("000")) junior.setCode("000");
            junior.setType(DepartmentType.ACADEMIC);
            departmentRepository.save(junior);
        }
        if (departmentRepository.findByNameIgnoreCase("IT").isEmpty()) {
            Department it = departmentRepository.findByNameIgnoreCase("IT Department").orElseGet(Department::new);
            it.setName("IT");
            it.setType(DepartmentType.STAFF_ONLY);
            departmentRepository.save(it);
        }

        // Consolidate names used by older seed versions without losing staff/student/class/subject links.
        mergeLegacyDepartment("Junior Secondary", "Junior");
        mergeLegacyDepartment("IT Department", "IT");
    }

    private void mergeLegacyDepartment(String legacyName, String canonicalName) {
        var legacy = departmentRepository.findByNameIgnoreCase(legacyName);
        var canonical = departmentRepository.findByNameIgnoreCase(canonicalName);
        if (legacy.isEmpty() || canonical.isEmpty()) return;

        Long oldId = legacy.get().getId();
        Long canonicalId = canonical.get().getId();
        jdbcTemplate.update("UPDATE students SET department_id = ? WHERE department_id = ?", canonicalId, oldId);
        jdbcTemplate.update("UPDATE staff SET department_id = ? WHERE department_id = ?", canonicalId, oldId);
        jdbcTemplate.update("UPDATE subjects SET department_id = ? WHERE department_id = ?", canonicalId, oldId);
        jdbcTemplate.update("UPDATE classrooms SET department_id = ? WHERE department_id = ?", canonicalId, oldId);
        if (canonical.get().getHeadStaff() == null && legacy.get().getHeadStaff() != null) {
            canonical.get().setHeadStaff(legacy.get().getHeadStaff());
            departmentRepository.save(canonical.get());
        }
        departmentRepository.delete(legacy.get());
    }
}
