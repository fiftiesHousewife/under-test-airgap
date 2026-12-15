-- Each CHECK constraint's clause with each column it holds, as constraint, table, column and clause, the names
-- lowercased: the explorer keeps those that hold one column alone, as rules on one field's values
SELECT LOWER(k.CONSTRAINT_NAME), LOWER(u.TABLE_NAME), LOWER(u.COLUMN_NAME), k.CHECK_CLAUSE
FROM INFORMATION_SCHEMA.CHECK_CONSTRAINTS k
JOIN INFORMATION_SCHEMA.CONSTRAINT_COLUMN_USAGE u
  ON u.CONSTRAINT_SCHEMA = k.CONSTRAINT_SCHEMA AND u.CONSTRAINT_NAME = k.CONSTRAINT_NAME
WHERE UPPER(u.TABLE_SCHEMA) NOT IN ('INFORMATION_SCHEMA', 'AIRGAP_BASELINE', 'AIRGAP_DATA')
ORDER BY 1, 2, 3
