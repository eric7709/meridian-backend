-- Run once on an existing PostgreSQL database before deploying with ddl-auto=validate.
-- The relationship is optional so existing classrooms remain valid without a department.
ALTER TABLE classrooms
    ADD COLUMN IF NOT EXISTS department_id BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'fk_classrooms_department'
    ) THEN
        ALTER TABLE classrooms
            ADD CONSTRAINT fk_classrooms_department
            FOREIGN KEY (department_id) REFERENCES departments(id)
            ON DELETE SET NULL;
    END IF;
END $$;
