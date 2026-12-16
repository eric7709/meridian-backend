package com.app.meridian.classroom;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ClassRoomRepository extends JpaRepository<ClassRoom, Long>, JpaSpecificationExecutor<ClassRoom> {

    boolean existsByNameIgnoreCase(String value);
    boolean existsByNameIgnoreCaseAndIdNot(String value, Long id);
    Optional<ClassRoom> findByNameIgnoreCase(String value);

    long countByFormTeacherIsNull();

    java.util.List<ClassRoom> findByFormTeacherId(Long staffId);

    java.util.List<ClassRoom> findByCaptainId(Long captainId);
    java.util.List<ClassRoom> findByAssistantCaptainId(Long assistantCaptainId);
}
