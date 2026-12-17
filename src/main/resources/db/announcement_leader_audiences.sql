-- Announcements can now be addressed to prefects, class captains, or both
-- (audience = 'PREFECTS', 'CLASS_CAPTAINS', 'STUDENT_LEADERS').
-- ddl-auto=update does not widen the CHECK constraint Hibernate put on the audience column,
-- so run this once on an existing database (before deploying with ddl-auto=validate too):
ALTER TABLE announcements DROP CONSTRAINT IF EXISTS announcements_audience_check;
ALTER TABLE announcements
    ADD CONSTRAINT announcements_audience_check
    CHECK (audience IN ('ALL', 'STUDENT', 'TEACHER', 'SPECIFIC',
                        'PREFECTS', 'CLASS_CAPTAINS', 'STUDENT_LEADERS'));
