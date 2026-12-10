SELECT constraint_name FROM information_schema.table_constraints
WHERE constraint_schema = ? UNION SELECT index_name FROM information_schema.indexes
WHERE index_schema = ?
