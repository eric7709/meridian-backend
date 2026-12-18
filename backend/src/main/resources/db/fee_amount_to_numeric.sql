-- Run once on an existing Postgres database BEFORE deploying with ddl-auto=validate.
-- (ddl-auto=update does not change a column's type, and the old column is double precision.)
ALTER TABLE fee_payments
    ALTER COLUMN amount TYPE NUMERIC(12, 2) USING ROUND(amount::numeric, 2);
