package com.app.meridian.department;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface DepartmentRepository extends JpaRepository<Department, Long>, JpaSpecificationExecutor<Department> {

    boolean existsByNameIgnoreCase(String value);
    boolean existsByNameIgnoreCaseAndIdNot(String value, Long id);
    Optional<Department> findByNameIgnoreCase(String value);
    boolean existsByCode(String value);
    boolean existsByCodeAndIdNot(String value, Long id);

}
