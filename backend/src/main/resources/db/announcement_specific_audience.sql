-- Announcements can now be addressed to specific people (audience = 'SPECIFIC').
-- ddl-auto=update creates the announcement_recipients table by itself, but it does not
-- widen the CHECK constraint Hibernate put on the audience column, so do that once:
ALTER TABLE announcements DROP CONSTRAINT IF EXISTS announcements_audience_check;
ALTER TABLE announcements
    ADD CONSTRAINT announcements_audience_check
    CHECK (audience IN ('ALL', 'STUDENT', 'TEACHER', 'SPECIFIC'));
