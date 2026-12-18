-- Adds co-teacher support while retaining timetable_slots.assignment_id for backward compatibility.
CREATE TABLE IF NOT EXISTS timetable_slot_assignments (
    timetable_slot_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    CONSTRAINT pk_timetable_slot_assignments PRIMARY KEY (timetable_slot_id, assignment_id),
    CONSTRAINT fk_timetable_slot_assignments_slot FOREIGN KEY (timetable_slot_id) REFERENCES timetable_slots(id) ON DELETE CASCADE,
    CONSTRAINT fk_timetable_slot_assignments_assignment FOREIGN KEY (assignment_id) REFERENCES teaching_assignments(id) ON DELETE CASCADE
);
