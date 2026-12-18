-- Query-supporting indexes for high-volume filters, joins and ordered feeds.
-- Safe to apply more than once. Unique business-key indexes are already created by constraints.

CREATE INDEX IF NOT EXISTS idx_users_branch ON users (branch_id);
CREATE INDEX IF NOT EXISTS idx_users_role_active ON users (role, active);

CREATE INDEX IF NOT EXISTS idx_students_class_status ON students (current_class_id, status);
CREATE INDEX IF NOT EXISTS idx_students_department ON students (department_id);
CREATE INDEX IF NOT EXISTS idx_students_status ON students (status);
CREATE INDEX IF NOT EXISTS idx_student_guardians_student ON student_guardians (student_id);

CREATE INDEX IF NOT EXISTS idx_classrooms_branch_level ON classrooms (branch_id, level);
CREATE INDEX IF NOT EXISTS idx_classrooms_form_teacher ON classrooms (form_teacher_id);
CREATE INDEX IF NOT EXISTS idx_classrooms_department ON classrooms (department_id);
CREATE INDEX IF NOT EXISTS idx_staff_department_role ON staff (department_id, staff_role);
CREATE INDEX IF NOT EXISTS idx_staff_role ON staff (staff_role);
CREATE INDEX IF NOT EXISTS idx_academic_sessions_current ON academic_sessions (is_current);
CREATE INDEX IF NOT EXISTS idx_terms_active ON terms (is_active);

CREATE INDEX IF NOT EXISTS idx_enrollments_session_class ON enrollments (session_id, class_id);
CREATE INDEX IF NOT EXISTS idx_enrollments_class_session ON enrollments (class_id, session_id);
CREATE INDEX IF NOT EXISTS idx_attendance_term_student ON attendance (term_id, student_id);
CREATE INDEX IF NOT EXISTS idx_attendance_date_student ON attendance (date, student_id);

CREATE INDEX IF NOT EXISTS idx_teaching_assignments_teacher_session ON teaching_assignments (teacher_id, session_id);
CREATE INDEX IF NOT EXISTS idx_teaching_assignments_class_session ON teaching_assignments (class_id, session_id);
CREATE INDEX IF NOT EXISTS idx_teaching_assignments_session ON teaching_assignments (session_id);
CREATE INDEX IF NOT EXISTS idx_result_sheets_term_status ON result_sheets (term_id, status);
CREATE INDEX IF NOT EXISTS idx_result_sheets_status_submitted ON result_sheets (status, submitted_at);
CREATE INDEX IF NOT EXISTS idx_scores_student ON scores (student_id);
CREATE INDEX IF NOT EXISTS idx_term_reports_term ON term_reports (term_id);
CREATE INDEX IF NOT EXISTS idx_timetable_term_start ON timetable_slots (term_id, start_time);
CREATE INDEX IF NOT EXISTS idx_timetable_assignment_term ON timetable_slots (assignment_id, term_id);

CREATE INDEX IF NOT EXISTS idx_fee_payments_term_paid ON fee_payments (term_id, paid_on);
CREATE INDEX IF NOT EXISTS idx_fee_payments_student_term ON fee_payments (student_id, term_id);
CREATE INDEX IF NOT EXISTS idx_fee_plans_term ON fee_plans (term_id);
CREATE INDEX IF NOT EXISTS idx_online_payments_student_term_status ON online_fee_payments (student_id, term_id, status);
CREATE INDEX IF NOT EXISTS idx_online_payments_status_created ON online_fee_payments (status, created_at);

CREATE INDEX IF NOT EXISTS idx_notifications_recipient_read_created ON notifications (recipient_id, read_at, created_at);
CREATE INDEX IF NOT EXISTS idx_leave_status_dates ON leave_requests (status, from_date, to_date);
CREATE INDEX IF NOT EXISTS idx_leave_staff_status ON leave_requests (staff_id, status);
CREATE INDEX IF NOT EXISTS idx_audit_created ON audit_logs (created_at);
CREATE INDEX IF NOT EXISTS idx_audit_actor_created ON audit_logs (actor_id, created_at);
CREATE INDEX IF NOT EXISTS idx_audit_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_support_status_created ON support_tickets (status, created_at);
CREATE INDEX IF NOT EXISTS idx_support_user_created ON support_tickets (user_id, created_at);

CREATE INDEX IF NOT EXISTS idx_announcements_branch_audience_created ON announcements (branch_id, audience, created_at);
CREATE INDEX IF NOT EXISTS idx_announcement_recipients_announcement ON announcement_recipients (announcement_id);
CREATE INDEX IF NOT EXISTS idx_announcement_recipients_user ON announcement_recipients (user_id);
CREATE INDEX IF NOT EXISTS idx_prefect_assignments_student ON prefect_assignments (student_id);
CREATE INDEX IF NOT EXISTS idx_prefect_assignments_branch ON prefect_assignments (branch_id);
