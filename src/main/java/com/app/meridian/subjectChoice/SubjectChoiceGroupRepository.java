package com.app.meridian.subjectChoice;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SubjectChoiceGroupRepository extends JpaRepository<SubjectChoiceGroup, Long> { List<SubjectChoiceGroup> findByClassRoomIdOrderById(Long classId); }
