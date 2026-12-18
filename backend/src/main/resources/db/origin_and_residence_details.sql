-- Run once on an existing PostgreSQL database before deploying with ddl-auto=validate.
-- Extra origin and residence details collected when registering staff and students.
-- Columns are nullable so records created before this change stay valid; the registration
-- forms and APIs now require them for every new record.
ALTER TABLE staff
    ADD COLUMN IF NOT EXISTS place_of_birth    VARCHAR(255),
    ADD COLUMN IF NOT EXISTS hometown          VARCHAR(255),
    ADD COLUMN IF NOT EXISTS residential_state VARCHAR(255),
    ADD COLUMN IF NOT EXISTS residential_lga   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS residential_city  VARCHAR(255);

ALTER TABLE students
    ADD COLUMN IF NOT EXISTS place_of_birth    VARCHAR(255),
    ADD COLUMN IF NOT EXISTS hometown          VARCHAR(255),
    ADD COLUMN IF NOT EXISTS residential_state VARCHAR(255),
    ADD COLUMN IF NOT EXISTS residential_lga   VARCHAR(255),
    ADD COLUMN IF NOT EXISTS residential_city  VARCHAR(255);
