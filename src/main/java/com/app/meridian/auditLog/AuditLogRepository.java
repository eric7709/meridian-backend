package com.app.meridian.auditLog;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    List<AuditLog> findTop15ByOrderByCreatedAtDesc();

    List<AuditLog> findTop15ByCreatedAtBetweenOrderByCreatedAtDesc(
            java.time.LocalDateTime from, java.time.LocalDateTime to);

}
