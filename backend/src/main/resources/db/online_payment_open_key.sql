-- Run once on an existing Postgres database BEFORE deploying with ddl-auto=validate.
-- (With the default ddl-auto=update the app adds the column and the constraint itself.)
--
-- One open Paystack checkout per student and term. open_key holds "studentId:termId" while an attempt is
-- PENDING and is NULL once it is settled. The unique constraint makes the database refuse a second open
-- checkout, even when two requests arrive together. NULLs never clash, so settled attempts are unaffected.

ALTER TABLE online_fee_payments ADD COLUMN IF NOT EXISTS open_key VARCHAR(255);
ALTER TABLE online_fee_payments ADD CONSTRAINT uk_online_fee_payments_open_key UNIQUE (open_key);

-- Mark the attempts that are open right now. Only the newest PENDING attempt of a student and term can hold
-- the key; an older duplicate stays PENDING without one and is settled by the app's normal checks.
UPDATE online_fee_payments p
SET open_key = CAST(p.student_id AS VARCHAR) || ':' || CAST(p.term_id AS VARCHAR)
WHERE p.status = 'PENDING'
  AND p.id = (SELECT MAX(q.id) FROM online_fee_payments q
              WHERE q.student_id = p.student_id AND q.term_id = p.term_id AND q.status = 'PENDING');
