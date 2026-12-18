-- Normalize existing staff numbers to STFYYYYNNN (no separators).
-- Examples: STF/2026/001 -> STF2026001; STF/001 -> STF2026001.
UPDATE staff
SET staff_no = CASE
    WHEN staff_no ~ '^STF/?[0-9]{4}/?[0-9]{3}$'
        THEN regexp_replace(staff_no, '^STF/?([0-9]{4})/?([0-9]{3})$', 'STF\1\2')
    WHEN staff_no ~ '^STF/?[0-9]{1,3}$'
        THEN 'STF' || EXTRACT(YEAR FROM CURRENT_DATE)::int::text || lpad(regexp_replace(staff_no, '^STF/?', ''), 3, '0')
    ELSE replace(staff_no, '/', '')
END
WHERE staff_no LIKE 'STF%';
