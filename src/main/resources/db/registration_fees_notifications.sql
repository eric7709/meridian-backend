-- Run once on an existing Postgres database BEFORE deploying with ddl-auto=validate.
-- (With the default ddl-auto=update the app creates all of this itself.)

ALTER TABLE departments ADD COLUMN IF NOT EXISTS code VARCHAR(3);
ALTER TABLE departments ADD CONSTRAINT uk_departments_code UNIQUE (code);
-- give every existing department a distinct 3-digit code before registering students, e.g.:
-- UPDATE departments SET code = '511' WHERE name = 'Sciences';

ALTER TABLE students
    ADD COLUMN IF NOT EXISTS admission_year INTEGER,
    ADD COLUMN IF NOT EXISTS nationality VARCHAR(255),
    ADD COLUMN IF NOT EXISTS state_of_origin VARCHAR(255),
    ADD COLUMN IF NOT EXISTS lga_of_origin VARCHAR(255),
    ADD COLUMN IF NOT EXISTS religion VARCHAR(255),
    ADD COLUMN IF NOT EXISTS home_address VARCHAR(255),
    ADD COLUMN IF NOT EXISTS blood_group VARCHAR(255),
    ADD COLUMN IF NOT EXISTS genotype VARCHAR(255),
    ADD COLUMN IF NOT EXISTS medical_notes VARCHAR(1000),
    ADD COLUMN IF NOT EXISTS previous_school VARCHAR(255),
    ADD COLUMN IF NOT EXISTS department_id BIGINT REFERENCES departments(id) ON DELETE SET NULL;

-- New tables: student_guardians, admission_sequences, fee_structures, notifications.
-- Let Hibernate create them once (DDL_AUTO=update) or generate the DDL from the entities.

-- Paystack: online_fee_payments is created by Hibernate like the other new tables.
-- Set PAYSTACK_SECRET_KEY (and PAYSTACK_CALLBACK_URL in production) before turning online payment on.

-- Staff-only departments (juniors have no department): add the column, then the units.
ALTER TABLE departments ADD COLUMN IF NOT EXISTS type VARCHAR(255);
INSERT INTO departments (name, type, created_at, updated_at) VALUES
  ('Junior Secondary', 'STAFF_ONLY', now(), now()),
  ('IT', 'STAFF_ONLY', now(), now()),
  ('Senate', 'STAFF_ONLY', now(), now()),
  ('School Owner', 'STAFF_ONLY', now(), now())
ON CONFLICT (name) DO NOTHING;
