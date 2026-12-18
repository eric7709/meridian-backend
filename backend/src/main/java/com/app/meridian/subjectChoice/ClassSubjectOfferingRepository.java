package com.app.meridian.subjectChoice;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ClassSubjectOfferingRepository extends JpaRepository<ClassSubjectOffering, Long> { List<ClassSubjectOffering> findByClassRoomId(Long classId); }
